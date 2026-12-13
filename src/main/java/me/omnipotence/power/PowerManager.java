package me.omnipotence.power;

import me.omnipotence.Items;
import me.omnipotence.OmnipotencePlugin;
import me.omnipotence.Text;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Who has which powers, which passives are on, cooldowns, and the passive tick loop. */
public final class PowerManager {

    public static final class State {
        public final UUID id;
        public boolean omnipotent;
        public String shardPower;
        public final LinkedHashSet<String> enabled = new LinkedHashSet<>();
        public String selected;
        public final List<String> favorites = new ArrayList<>();
        /** The 8 powers equipped for Power Mode (keys 1-8). null = empty slot. */
        public final String[] loadout = new String[8];
        final Map<String, Long> cooldowns = new HashMap<>();
        public long silencedUntil;
        public long woundedUntil;
        public long lastRebirth;
        boolean suspended;

        State(UUID id) { this.id = id; }
    }

    private final OmnipotencePlugin plugin;
    private final Map<UUID, State> states = new HashMap<>();
    private long tick;
    private static boolean skipCooldown;

    public PowerManager(OmnipotencePlugin plugin) {
        this.plugin = plugin;
    }

    /** Called by a power that did something but should not start its cooldown (e.g. "grab" half of grab/throw). */
    public static void noCooldown() {
        skipCooldown = true;
    }

    private PowerRegistry reg() { return plugin.registry(); }

    public State state(Player p) { return states.get(p.getUniqueId()); }
    public State state(UUID id) { return states.get(id); }
    public Map<UUID, State> states() { return states; }

    public boolean isDisabledInConfig(String id) {
        return plugin.getConfig().getStringList("disabled-powers").contains(id);
    }

    public boolean canUse(Player p, Power power) {
        State s = state(p);
        if (s == null || power == null || isDisabledInConfig(power.id)) return false;
        return s.omnipotent || power.id.equals(s.shardPower);
    }

    /** Is this passive on and working right now? */
    public boolean has(Player p, String id) {
        State s = states.get(p.getUniqueId());
        if (s == null || !s.enabled.contains(id)) return false;
        return s.silencedUntil <= System.currentTimeMillis();
    }

    public boolean isWounded(Player p) {
        State s = state(p);
        return s != null && s.woundedUntil > System.currentTimeMillis();
    }

    public void wound(Player p, int seconds) {
        State s = state(p);
        if (s != null) s.woundedUntil = System.currentTimeMillis() + seconds * 1000L;
    }

    // ---------------- granting ----------------

    public void makeOmnipotent(Player p) {
        revoke(p.getUniqueId());
        State s = new State(p.getUniqueId());
        s.omnipotent = true;
        states.put(p.getUniqueId(), s);
        for (String id : plugin.getConfig().getStringList("auto-enable-forms")) {
            Power pw = reg().get(id);
            if (pw != null && pw.isForm() && !isDisabledInConfig(id)) enablePassive(p, pw);
        }
        String[] def = {"annihilation_beam", "earth_rip", "telekinetic_grab", "spirit_bomb", "time_stop", "black_hole", "teleport", "titan_form"};
        for (int i = 0; i < 8; i++) s.loadout[i] = reg().get(def[i]) != null && !isDisabledInConfig(def[i]) ? def[i] : null;
        ensureItems(p);
    }

    public void makeShard(Player p, String powerId) {
        revoke(p.getUniqueId());
        Power pw = reg().get(powerId);
        if (pw == null) return;
        State s = new State(p.getUniqueId());
        s.shardPower = powerId;
        s.selected = powerId;
        states.put(p.getUniqueId(), s);
        if (pw.isForm()) enablePassive(p, pw);
        ensureItems(p);
        Text.title(p, "<light_purple><bold>DIVINE SHARD", "<white>You received: <rainbow>" + pw.name, 10, 70, 20);
        Text.send(p, "<gray>A shard of the shattered god is yours: <light_purple>" + pw.name + "<gray> — " + pw.description
                + (pw.isForm() ? " <dark_gray>(always on)" : " <dark_gray>(right-click your Divine Shard)"));
        p.playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 1f, 1f);
    }

    /** Makes sure the right items are in the player's inventory. */
    public void ensureItems(Player p) {
        State s = state(p);
        if (s == null) return;
        if (s.omnipotent && !Items.hasItem(p, Items::isScepter) && !plugin.powerBar().inMode(p)) Items.give(p, Items.scepter());
        if (!s.omnipotent && s.shardPower != null) {
            Power pw = reg().get(s.shardPower);
            if (pw != null && !pw.isForm() && !Items.hasItem(p, it -> Items.shardPower(it) != null)) {
                Items.give(p, Items.shard(pw));
            }
        }
    }

    /** Takes all powers away from this player (and their special items, if online). */
    public void revoke(UUID id) {
        State s = states.get(id);
        if (s == null) return;
        Player p = Bukkit.getPlayer(id);
        if (p != null) {
            plugin.powerBar().exit(p);
            runDisableHooks(p, s);
            Items.removeAll(p, Items::isSpecial);
            plugin.telekinesis().drop(p);
        }
        states.remove(id);
    }

    public void revokeAll() {
        for (UUID id : new ArrayList<>(states.keySet())) revoke(id);
    }

    public void revokeShards() {
        for (State s : new ArrayList<>(states.values())) if (!s.omnipotent) revoke(s.id);
    }

    // ---------------- passives ----------------

    public void toggle(Player p, Power pw) {
        State s = state(p);
        if (s == null || !pw.isForm() || !canUse(p, pw)) return;
        if (s.enabled.contains(pw.id)) disablePassive(p, pw);
        else enablePassive(p, pw);
        plugin.powerBar().refresh(p);
    }

    public void enablePassive(Player p, Power pw) {
        State s = state(p);
        if (s == null || s.enabled.contains(pw.id)) return;
        // giant and tiny can't both be on
        if (pw.id.equals("giant")) disablePassive(p, reg().get("tiny"));
        if (pw.id.equals("tiny")) disablePassive(p, reg().get("giant"));
        s.enabled.add(pw.id);
        if (!s.suspended && pw.onEnable != null) safe(() -> pw.onEnable.run(p));
    }

    public void disablePassive(Player p, Power pw) {
        State s = state(p);
        if (s == null || pw == null || !s.enabled.remove(pw.id)) return;
        if (!s.suspended && pw.onDisable != null) safe(() -> pw.onDisable.run(p));
    }

    public void disableAllPassives(Player p) {
        State s = state(p);
        if (s == null) return;
        for (String id : new ArrayList<>(s.enabled)) disablePassive(p, reg().get(id));
    }

    private void runDisableHooks(Player p, State s) {
        if (s.suspended) return;
        for (String id : s.enabled) {
            Power pw = reg().get(id);
            if (pw != null && pw.onDisable != null) safe(() -> pw.onDisable.run(p));
        }
    }

    private void runEnableHooks(Player p, State s) {
        for (String id : s.enabled) {
            Power pw = reg().get(id);
            if (pw != null && pw.onEnable != null) safe(() -> pw.onEnable.run(p));
        }
    }

    /** Shuts off all passives for a while (the Killer's Nullify ability). */
    public void silence(Player p, int seconds) {
        State s = state(p);
        if (s == null) return;
        s.silencedUntil = System.currentTimeMillis() + seconds * 1000L;
        if (!s.suspended) {
            runDisableHooks(p, s);
            s.suspended = true;
        }
    }

    /** After join / respawn: turn passive effects back on. */
    public void reapply(Player p) {
        State s = state(p);
        if (s == null) return;
        if (!s.suspended) {
            runDisableHooks(p, s);
            runEnableHooks(p, s);
        }
        ensureItems(p);
    }

    public void onQuit(Player p) {
        State s = state(p);
        if (s == null) return;
        runDisableHooks(p, s);
        plugin.telekinesis().drop(p);
    }

    // ---------------- casting ----------------

    public double cooldownMultiplier(State s) {
        return s.omnipotent
                ? plugin.getConfig().getDouble("omnipotent-cooldown-multiplier", 1.0)
                : plugin.getConfig().getDouble("shatter.cooldown-multiplier", 2.5);
    }

    public long cooldownLeft(Player p, String id) {
        State s = state(p);
        if (s == null) return 0;
        Long until = s.cooldowns.get(id);
        return until == null ? 0 : Math.max(0, until - System.currentTimeMillis());
    }

    public void cast(Player p, String id) {
        Power pw = reg().get(id);
        State s = state(p);
        if (pw == null || s == null) return;
        if (!canUse(p, pw)) {
            Text.actionBar(p, "<red>You can't use that power.");
            return;
        }
        if (pw.isForm()) {
            toggle(p, pw);
            Text.actionBar(p, pw.name + ": " + (s.enabled.contains(pw.id) ? "<green>ON" : "<red>OFF"));
            return;
        }
        long left = cooldownLeft(p, id);
        if (left > 0) {
            Text.actionBar(p, "<gray>⏳ <white>" + pw.name + " <gray>ready in <yellow>"
                    + String.format("%.1f", left / 1000.0) + "s");
            return;
        }
        skipCooldown = false;
        boolean ok;
        try {
            ok = pw.cast.run(p);
        } catch (Throwable t) {
            plugin.getLogger().warning("Power " + id + " failed: " + t);
            ok = false;
        }
        if (ok && !skipCooldown) {
            long cd = (long) (pw.cooldownTicks * 50L * cooldownMultiplier(s));
            if (cd > 0) s.cooldowns.put(id, System.currentTimeMillis() + cd);
            plugin.powerBar().showCooldown(p, pw, (int) (cd / 50));
        } else if (!ok) {
            Text.actionBar(p, "<gray>" + pw.name + ": <red>no target");
        }
        skipCooldown = false;
    }

    // ---------------- loop ----------------

    public void start() {
        Bukkit.getScheduler().runTaskTimer(plugin, this::loop, 1L, 1L);
    }

    private void loop() {
        tick++;
        long now = System.currentTimeMillis();
        for (State s : new ArrayList<>(states.values())) {
            Player p = Bukkit.getPlayer(s.id);
            if (p == null || !p.isOnline() || p.isDead()) continue;
            if (s.suspended && s.silencedUntil <= now) {
                s.suspended = false;
                runEnableHooks(p, s);
                Text.actionBar(p, "<green>Your powers return.");
            }
            if (s.suspended) continue;
            for (String id : new ArrayList<>(s.enabled)) {
                Power pw = reg().get(id);
                if (pw == null || pw.tick == null || tick % pw.tickEvery != 0) continue;
                final long t = tick;
                safe(() -> pw.tick.run(p, t));
            }
        }
    }

    public void shutdown() {
        for (State s : states.values()) {
            Player p = Bukkit.getPlayer(s.id);
            if (p != null) runDisableHooks(p, s);
        }
    }

    private void safe(Runnable r) {
        try {
            r.run();
        } catch (Throwable t) {
            plugin.getLogger().warning("Power error: " + t);
        }
    }

    // ---------------- saving ----------------

    public void save(ConfigurationSection sec) {
        for (State s : states.values()) {
            ConfigurationSection c = sec.createSection(s.id.toString());
            c.set("omnipotent", s.omnipotent);
            c.set("shard", s.shardPower);
            c.set("enabled", new ArrayList<>(s.enabled));
            c.set("selected", s.selected);
            c.set("favorites", s.favorites);
            c.set("loadout", java.util.Arrays.asList(s.loadout));
        }
    }

    public void load(ConfigurationSection sec) {
        states.clear();
        if (sec == null) return;
        for (String key : sec.getKeys(false)) {
            ConfigurationSection c = sec.getConfigurationSection(key);
            if (c == null) continue;
            UUID id;
            try { id = UUID.fromString(key); } catch (IllegalArgumentException e) { continue; }
            State s = new State(id);
            s.omnipotent = c.getBoolean("omnipotent");
            s.shardPower = c.getString("shard");
            s.enabled.addAll(c.getStringList("enabled"));
            s.selected = c.getString("selected");
            s.favorites.addAll(c.getStringList("favorites"));
            List<?> lo = c.getList("loadout");
            if (lo != null) for (int i = 0; i < Math.min(8, lo.size()); i++) s.loadout[i] = lo.get(i) == null ? null : String.valueOf(lo.get(i));
            states.put(id, s);
            Player p = Bukkit.getPlayer(id);
            if (p != null) reapply(p);
        }
    }
}
