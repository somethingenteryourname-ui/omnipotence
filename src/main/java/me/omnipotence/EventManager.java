package me.omnipotence;

import me.omnipotence.power.MovementPowers;
import me.omnipotence.power.Power;
import me.omnipotence.power.PowerManager;
import me.omnipotence.power.WorldPowers;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** The Omnipotence event: who is the god, how long is left, and what happens at the end. */
public final class EventManager {

    public enum Phase { IDLE, ACTIVE, SHATTERED }

    public static final long TICKS_PER_DAY = 24000L;

    private final OmnipotencePlugin plugin;
    private final File dataFile;

    private Phase phase = Phase.IDLE;
    private UUID omnipotent;
    private String omniName = "?";
    private long elapsedTicks;
    private String eventId = "none";
    private boolean sigilCrafted;
    private boolean killerForged;
    private final List<String> shardPool = new ArrayList<>();

    private final BossBar bar = BossBar.bossBar(Text.mm(""), 1f, BossBar.Color.PURPLE, BossBar.Overlay.NOTCHED_10);
    private boolean barShown;

    public EventManager(OmnipotencePlugin plugin) {
        this.plugin = plugin;
        this.dataFile = new File(plugin.getDataFolder(), "data.yml");
    }

    // ---------------- getters ----------------

    public Phase phase() { return phase; }
    public boolean isActive() { return phase == Phase.ACTIVE; }
    public UUID omnipotentId() { return omnipotent; }
    public String omnipotentName() { return omniName; }
    public String eventId() { return eventId; }
    public boolean sigilCrafted() { return sigilCrafted; }
    public void setSigilCrafted(boolean b) { sigilCrafted = b; save(); }
    public boolean killerForged() { return killerForged; }
    public void setKillerForged(boolean b) { killerForged = b; save(); }

    public boolean isOmnipotent(Player p) {
        return phase == Phase.ACTIVE && p.getUniqueId().equals(omnipotent);
    }

    public Player omnipotentPlayer() {
        return phase == Phase.ACTIVE && omnipotent != null ? Bukkit.getPlayer(omnipotent) : null;
    }

    public int durationDays() {
        return Math.max(1, plugin.getConfig().getInt("duration-days", 10));
    }

    public long durationTicks() {
        return durationDays() * TICKS_PER_DAY;
    }

    public long ticksLeft() {
        return Math.max(0, durationTicks() - elapsedTicks);
    }

    public String timeLeftText() {
        if (phase != Phase.ACTIVE) return "-";
        long left = ticksLeft();
        long days = left / TICKS_PER_DAY;
        long hours = (left % TICKS_PER_DAY) / 1000;
        return days + "d " + hours + "h";
    }

    // ---------------- lifecycle ----------------

    public void setDays(int days) {
        plugin.getConfig().set("duration-days", Math.max(1, days));
        plugin.saveConfig();
        updateBar();
        if (phase == Phase.ACTIVE && elapsedTicks >= durationTicks()) timeout();
    }

    /** Starts the event. chosen may be null to pick a random online player. */
    public Player start(Player chosen) {
        if (phase == Phase.ACTIVE) stop(false);
        plugin.powers().revokeShards();
        shardPool.clear();

        if (chosen == null) {
            List<Player> pool = new ArrayList<>();
            for (Player p : Bukkit.getOnlinePlayers()) if (p.hasPermission("omnipotence.eligible")) pool.add(p);
            if (pool.isEmpty()) return null;
            chosen = pool.get(Fx.rng().nextInt(pool.size()));
        }
        phase = Phase.ACTIVE;
        omnipotent = chosen.getUniqueId();
        omniName = chosen.getName();
        elapsedTicks = 0;
        eventId = UUID.randomUUID().toString().substring(0, 8);
        sigilCrafted = false;
        killerForged = false;
        plugin.trials().reset();
        plugin.killer().clearState();
        plugin.powers().makeOmnipotent(chosen);

        Player god = chosen;
        Location l = god.getLocation();
        l.getWorld().strikeLightningEffect(l);
        l.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, l.clone().add(0, 1, 0), 200, 0.5, 1.5, 0.5, 0.6);
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.playSound(p.getLocation(), Sound.ENTITY_WITHER_SPAWN, 0.8f, 0.7f);
            if (p.equals(god)) {
                Text.title(p, "<rainbow><bold>YOU ARE OMNIPOTENT", "<gray>Sneak + right-click the Scepter to see your " + plugin.registry().all().size() + " powers", 10, 100, 20);
            } else {
                Text.title(p, "<rainbow><bold>" + Text.esc(god.getName()), "<gray>has become <light_purple>OMNIPOTENT", 10, 80, 20);
            }
        }
        Text.broadcast("<white>" + Text.esc(god.getName()) + " <gray>has been granted the power of <rainbow><bold>OMNIPOTENCE</bold></rainbow> <gray>for <yellow>"
                + durationDays() + " Minecraft days<gray>.");
        Text.broadcast("<gray>Only the <rainbow>Omnipotent Killer</rainbow> <gray>can stop them. Type <yellow>/omni trials</yellow> <gray>to learn how to forge it.");
        showBarToAll();
        updateBar();
        save();
        return god;
    }

    /** Ends the event, removing the Omnipotent's powers. */
    public void stop(boolean announce) {
        if (omnipotent != null) {
            Player p = Bukkit.getPlayer(omnipotent);
            if (p != null) MovementPowers.endAstral(p);
            plugin.powers().revoke(omnipotent);
        }
        WorldPowers.unfreezeAll();
        hideBar();
        if (announce && phase == Phase.ACTIVE) Text.broadcast("<gray>The Omnipotence event was ended by an admin.");
        phase = Phase.IDLE;
        omnipotent = null;
        save();
    }

    /** Clears everything: shards too. */
    public void reset() {
        stop(false);
        plugin.powers().revokeAll();
        shardPool.clear();
        phase = Phase.IDLE;
        save();
    }

    private void timeout() {
        Text.broadcast("<white>" + Text.esc(omniName) + " <gray>survived all <yellow>" + durationDays()
                + " days <gray>as the Omnipotent. Their power fades...");
        Text.titleAll("<gray>The god's time is over", "<white>" + Text.esc(omniName) + " <gray>was never defeated", 10, 70, 20);
        if (plugin.getConfig().getBoolean("shatter-on-timeout", false)) {
            Player p = omnipotentPlayer();
            shatter(null, p != null ? p.getLocation() : null);
        } else {
            stop(false);
        }
    }

    /** The Omnipotent was slain by the Killer: their power is split among every player. */
    public void shatter(Player slayer, Location where) {
        if (phase != Phase.ACTIVE) return;
        String god = omniName;
        if (omnipotent != null) {
            Player p = Bukkit.getPlayer(omnipotent);
            if (p != null) MovementPowers.endAstral(p);
            plugin.powers().revoke(omnipotent);
        }
        WorldPowers.unfreezeAll();
        hideBar();
        omnipotent = null;

        if (where != null) {
            where.getWorld().strikeLightningEffect(where);
            where.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, where, 5, 1, 1, 1, 0);
            where.getWorld().spawnParticle(Particle.END_ROD, where, 500, 0.5, 0.5, 0.5, 1.2);
            Fx.repeat(40, 1, i -> Fx.rainbowRing(where, 1 + i * 0.6, 40, 2f));
        }
        for (Player p : Bukkit.getOnlinePlayers()) p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 0.6f);
        Text.titleAll("<rainbow><bold>THE GOD HAS FALLEN",
                slayer != null ? "<white>" + Text.esc(slayer.getName()) + " <gray>slew <white>" + Text.esc(god) : "<gray>The power shatters...", 10, 100, 30);
        Text.broadcast(slayer != null
                ? "<white>" + Text.esc(slayer.getName()) + " <gray>struck down <white>" + Text.esc(god) + " <gray>with the <rainbow>Omnipotent Killer</rainbow><gray>!"
                : "<gray>The power of <white>" + Text.esc(god) + " <gray>shatters.");

        if (!plugin.getConfig().getBoolean("shatter.enabled", true)) {
            phase = Phase.IDLE;
            save();
            return;
        }
        phase = Phase.SHATTERED;
        buildShardPool();
        Text.broadcast("<light_purple>The god's power shatters into pieces and spreads across the server... <gray>everyone receives <white>one power<gray>!");
        Fx.later(60, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) giveShard(p);
            save();
        });
        save();
    }

    private void buildShardPool() {
        shardPool.clear();
        List<String> excluded = plugin.getConfig().getStringList("shatter.excluded");
        for (Power pw : plugin.registry().all()) {
            if (excluded.contains(pw.id) || plugin.powers().isDisabledInConfig(pw.id)) continue;
            shardPool.add(pw.id);
        }
        Collections.shuffle(shardPool);
    }

    /** Gives a player one random power from the shattered god (no duplicates until the pool runs out). */
    public void giveShard(Player p) {
        if (phase != Phase.SHATTERED || plugin.powers().state(p) != null) return;
        if (shardPool.isEmpty()) buildShardPool();
        Set<String> taken = new HashSet<>();
        for (PowerManager.State s : plugin.powers().states().values()) if (s.shardPower != null) taken.add(s.shardPower);
        String pick = null;
        for (String id : shardPool) if (!taken.contains(id)) { pick = id; break; }
        if (pick == null) pick = shardPool.get(Fx.rng().nextInt(shardPool.size()));
        plugin.powers().makeShard(p, pick);
    }

    // ---------------- ticking ----------------

    public void start() {
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
        Bukkit.getScheduler().runTaskTimer(plugin, this::save, 20L * 60, 20L * 60);
    }

    private void tick() {
        if (phase != Phase.ACTIVE) return;
        Player god = omnipotentPlayer();
        boolean pause = plugin.getConfig().getBoolean("pause-when-offline", true);
        if (god != null || !pause) elapsedTicks += 20;
        if (elapsedTicks >= durationTicks()) {
            timeout();
            return;
        }
        updateBar();
        if (god != null) {
            PowerManager.State s = plugin.powers().state(god);
            Power sel = s == null ? null : plugin.registry().get(s.selected);
            if (Items.isScepter(god.getInventory().getItemInMainHand()) && sel != null) {
                long cd = plugin.powers().cooldownLeft(god, sel.id);
                Text.actionBar(god, "<rainbow>✦</rainbow> <white>" + sel.name + (cd > 0 ? " <red>" + String.format("%.1f", cd / 1000.0) + "s" : " <green>READY")
                        + " <dark_gray>| <gray>" + timeLeftText() + " left");
            }
        }
    }

    /** Sleeping through the night counts towards the event's days. */
    public void onNightSkip(long amount) {
        if (phase == Phase.ACTIVE && amount > 0) elapsedTicks += amount;
    }

    private void updateBar() {
        if (phase != Phase.ACTIVE) return;
        float prog = (float) Math.max(0, Math.min(1, ticksLeft() / (double) durationTicks()));
        bar.progress(prog);
        Player god = omnipotentPlayer();
        bar.name(Text.mm("<rainbow><bold>" + Text.esc(omniName) + "</bold></rainbow> <white>is OMNIPOTENT <dark_gray>• <yellow>"
                + timeLeftText() + " left" + (god == null ? " <gray>(offline, paused)" : "")
                + (killerForged ? " <dark_gray>• <rainbow>The Killer has been forged</rainbow>" : "")));
    }

    private void showBarToAll() {
        barShown = true;
        for (Player p : Bukkit.getOnlinePlayers()) p.showBossBar(bar);
    }

    private void hideBar() {
        barShown = false;
        for (Player p : Bukkit.getOnlinePlayers()) p.hideBossBar(bar);
    }

    public void onJoin(Player p) {
        if (barShown) p.showBossBar(bar);
        if (p.getUniqueId().equals(omnipotent)) omniName = p.getName();
        if (plugin.powers().state(p) != null) {
            plugin.powers().reapply(p);
        } else if (phase == Phase.SHATTERED && plugin.getConfig().getBoolean("shatter.late-joiners-get-power", true)) {
            Fx.later(40, () -> { if (p.isOnline()) giveShard(p); });
        }
    }

    // ---------------- saving ----------------

    public void save() {
        YamlConfiguration y = new YamlConfiguration();
        y.set("phase", phase.name());
        y.set("omnipotent", omnipotent == null ? null : omnipotent.toString());
        y.set("omni-name", omniName);
        y.set("elapsed-ticks", elapsedTicks);
        y.set("event-id", eventId);
        y.set("sigil-crafted", sigilCrafted);
        y.set("killer-forged", killerForged);
        y.set("shard-pool", shardPool);
        plugin.powers().save(y.createSection("powers"));
        plugin.trials().save(y.createSection("trials"));
        try {
            plugin.getDataFolder().mkdirs();
            y.save(dataFile);
        } catch (IOException e) {
            plugin.getLogger().warning("Could not save data.yml: " + e.getMessage());
        }
    }

    public void load() {
        if (!dataFile.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(dataFile);
        try {
            phase = Phase.valueOf(y.getString("phase", "IDLE"));
        } catch (IllegalArgumentException e) {
            phase = Phase.IDLE;
        }
        String o = y.getString("omnipotent");
        omnipotent = o == null ? null : UUID.fromString(o);
        omniName = y.getString("omni-name", "?");
        elapsedTicks = y.getLong("elapsed-ticks");
        eventId = y.getString("event-id", "none");
        sigilCrafted = y.getBoolean("sigil-crafted");
        killerForged = y.getBoolean("killer-forged");
        shardPool.clear();
        shardPool.addAll(y.getStringList("shard-pool"));
        if (phase == Phase.ACTIVE && omnipotent == null) phase = Phase.IDLE;
        plugin.powers().load(y.getConfigurationSection("powers"));
        plugin.trials().load(y.getConfigurationSection("trials"));
        if (phase == Phase.ACTIVE) {
            showBarToAll();
            updateBar();
        }
    }
}
