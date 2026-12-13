package me.omnipotence;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.ElderGuardian;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Warden;
import org.bukkit.entity.Wither;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** The trials players must complete before they can craft the Godslayer Sigil. */
public final class TrialManager implements Listener {

    public record Trial(String id, String name, String desc, int amount, Material icon) {}

    private static final class Gui implements InventoryHolder {
        Inventory inv;
        @Override public Inventory getInventory() { return inv; }
    }

    private final OmnipotencePlugin plugin;
    private final List<Trial> trials = new ArrayList<>();
    private final Map<String, Map<String, Integer>> progress = new HashMap<>();
    private final Set<String> announcedComplete = new HashSet<>();
    private final Map<UUID, Long> pendingEndurance = new HashMap<>();
    private final Map<UUID, Long> lastDeath = new HashMap<>();
    private final Map<UUID, Long> lastDefiance = new HashMap<>();

    public TrialManager(OmnipotencePlugin plugin) {
        this.plugin = plugin;
        loadTrials();
    }

    private static Material iconFor(String id) {
        return switch (id) {
            case "defiance" -> Material.IRON_SWORD;
            case "witness" -> Material.ENDER_EYE;
            case "endurance" -> Material.SHIELD;
            case "withers_bane" -> Material.NETHER_STAR;
            case "abyssal" -> Material.PRISMARINE_SHARD;
            case "deep_miner" -> Material.ANCIENT_DEBRIS;
            case "sculk_silencer" -> Material.ECHO_SHARD;
            default -> Material.PAPER;
        };
    }

    public void loadTrials() {
        trials.clear();
        ConfigurationSection sec = plugin.getConfig().getConfigurationSection("trials.list");
        if (sec == null) return;
        for (String id : sec.getKeys(false)) {
            ConfigurationSection t = sec.getConfigurationSection(id);
            if (t == null || !t.getBoolean("enabled", true)) continue;
            trials.add(new Trial(id, t.getString("name", id), t.getString("desc", ""), Math.max(1, t.getInt("amount", 1)), iconFor(id)));
        }
    }

    public List<Trial> trials() { return trials; }

    private boolean serverMode() {
        return "server".equalsIgnoreCase(plugin.getConfig().getString("trials.mode", "player"));
    }

    private String key(Player p) {
        return serverMode() ? "server" : p.getUniqueId().toString();
    }

    public int get(Player p, String id) {
        Map<String, Integer> m = progress.get(key(p));
        return m == null ? 0 : m.getOrDefault(id, 0);
    }

    private Trial trial(String id) {
        for (Trial t : trials) if (t.id().equals(id)) return t;
        return null;
    }

    public boolean complete(Player p) {
        if (trials.isEmpty()) return true;
        for (Trial t : trials) if (get(p, t.id()) < t.amount()) return false;
        return true;
    }

    /** Can this player count towards trials right now? */
    private boolean counts(Player p) {
        return p != null && plugin.events().isActive() && !plugin.events().isOmnipotent(p) && !plugin.events().killerForged();
    }

    public void add(Player p, String id, int amount) {
        if (!counts(p)) return;
        Trial t = trial(id);
        if (t == null) return;
        int before = get(p, id);
        if (before >= t.amount()) return;
        int now = Math.min(t.amount(), before + amount);
        progress.computeIfAbsent(key(p), k -> new HashMap<>()).put(id, now);
        if (now >= t.amount()) {
            if (serverMode()) Text.broadcast("<green>✔ Trial complete: <white>" + t.name() + " <gray>(by " + Text.esc(p.getName()) + ")");
            else {
                Text.send(p, "<green>✔ Trial complete: <white>" + t.name());
                p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.2f);
            }
            checkAll(p);
        } else if (id.equals("defiance") || id.equals("deep_miner")) {
            Text.actionBar(p, "<gray>Trial <white>" + t.name() + "<gray>: <yellow>" + now + "/" + t.amount());
        }
    }

    private void checkAll(Player p) {
        if (!complete(p)) return;
        String k = key(p);
        if (!announcedComplete.add(k)) return;
        if (serverMode()) {
            Text.broadcast("<rainbow><bold>ALL TRIALS COMPLETE!</bold></rainbow> <gray>Anyone can now craft the <white>Godslayer Sigil<gray>.");
            for (Player o : Bukkit.getOnlinePlayers()) {
                o.discoverRecipe(plugin.keys().sigilRecipe);
                o.playSound(o.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
            }
        } else {
            Text.title(p, "<rainbow><bold>TRIALS COMPLETE", "<gray>You may now craft the <white>Godslayer Sigil", 10, 80, 20);
            p.discoverRecipe(plugin.keys().sigilRecipe);
            p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
            Text.broadcast("<white>" + Text.esc(p.getName()) + " <gray>has completed every trial and can now forge the weapon that kills gods...");
        }
    }

    public void reset() {
        progress.clear();
        announcedComplete.clear();
        pendingEndurance.clear();
        lastDefiance.clear();
        loadTrials();
    }

    // ---------------- triggers ----------------

    public void onHitGod(Player attacker) {
        long now = System.currentTimeMillis();
        Long last = lastDefiance.get(attacker.getUniqueId());
        if (last != null && now - last < 600) return;
        lastDefiance.put(attacker.getUniqueId(), now);
        add(attacker, "defiance", 1);
    }

    public void onDivineHit(Player victim) {
        if (!counts(victim)) return;
        pendingEndurance.putIfAbsent(victim.getUniqueId(), System.currentTimeMillis());
    }

    public void start() {
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!plugin.events().isActive()) return;
            Player god = plugin.events().omnipotentPlayer();
            if (god != null) {
                for (Player p : god.getWorld().getPlayers()) {
                    if (p.equals(god) || p.getLocation().distanceSquared(god.getLocation()) > 40 * 40) continue;
                    add(p, "witness", 1);
                }
            }
            long now = System.currentTimeMillis();
            Iterator<Map.Entry<UUID, Long>> it = pendingEndurance.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<UUID, Long> e = it.next();
                if (now - e.getValue() < 10_000) continue;
                it.remove();
                Player p = Bukkit.getPlayer(e.getKey());
                Long died = lastDeath.get(e.getKey());
                if (p != null && !p.isDead() && (died == null || died < e.getValue())) {
                    add(p, "endurance", 1);
                }
            }
        }, 20L, 20L);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent e) {
        lastDeath.put(e.getEntity().getUniqueId(), System.currentTimeMillis());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onKill(EntityDeathEvent e) {
        LivingEntity dead = e.getEntity();
        String id = dead instanceof Wither ? "withers_bane" : dead instanceof ElderGuardian ? "abyssal" : dead instanceof Warden ? "sculk_silencer" : null;
        if (id == null) return;
        Set<Player> credit = new HashSet<>();
        if (dead.getKiller() != null) credit.add(dead.getKiller());
        for (Entity n : dead.getNearbyEntities(64, 64, 64)) if (n instanceof Player pl) credit.add(pl);
        for (Player p : credit) add(p, id, 1);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMine(BlockBreakEvent e) {
        if (e.getBlock().getType() == Material.ANCIENT_DEBRIS) add(e.getPlayer(), "deep_miner", 1);
    }

    // ---------------- GUI ----------------

    public void open(Player p) {
        Gui g = new Gui();
        Inventory inv = Bukkit.createInventory(g, 27, Text.mm("<dark_gray>Trials of the Godslayer"));
        g.inv = inv;
        int slot = 10;
        for (Trial t : trials) {
            int have = get(p, t.id());
            boolean done = have >= t.amount();
            ItemStack it = new ItemStack(t.icon());
            ItemMeta m = it.getItemMeta();
            m.displayName(Text.item((done ? "<green>✔ " : "<yellow>") + "<bold>" + t.name()));
            m.lore(Text.lore("<gray>" + t.desc(), "", (done ? "<green>" : "<white>") + Math.min(have, t.amount()) + " / " + t.amount()));
            if (done) m.setEnchantmentGlintOverride(true);
            m.addItemFlags(ItemFlag.values());
            it.setItemMeta(m);
            inv.setItem(slot++, it);
            if (slot == 17) slot = 19;
        }
        ItemStack info = Items.sigil();
        ItemMeta m = info.getItemMeta();
        m.getPersistentDataContainer().remove(plugin.keys().sigil);
        List<net.kyori.adventure.text.Component> lore = new ArrayList<>(Text.lore(
                "<gray>Finish every trial, then craft:",
                "",
                "<white>Netherite Ingot  Nether Star  Netherite Ingot",
                "<white>  Echo Shard  Heart of the Sea  Echo Shard",
                "<white>Netherite Ingot  Totem of Undying  Netherite Ingot",
                "",
                "<gray>Then at a <white>Smithing Table<gray>:",
                "<white>Sigil + any weapon + Netherite Ingot",
                "",
                plugin.events().sigilCrafted() ? "<red>The Sigil has already been crafted." : "<green>The Sigil has not been crafted yet.",
                complete(p) ? "<green>You can craft it!" : "<red>Complete the trials first.",
                serverMode() ? "<dark_gray>(Trials are shared by the whole server)" : "<dark_gray>(Your own progress)"));
        m.lore(lore);
        info.setItemMeta(m);
        inv.setItem(4, info);
        p.openInventory(inv);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (e.getInventory().getHolder() instanceof Gui) e.setCancelled(true);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getInventory().getHolder() instanceof Gui) e.setCancelled(true);
    }

    // ---------------- saving ----------------

    public void save(ConfigurationSection sec) {
        for (Map.Entry<String, Map<String, Integer>> e : progress.entrySet()) {
            ConfigurationSection c = sec.createSection(e.getKey());
            for (Map.Entry<String, Integer> t : e.getValue().entrySet()) c.set(t.getKey(), t.getValue());
        }
        sec.set("_announced", new ArrayList<>(announcedComplete));
    }

    public void load(ConfigurationSection sec) {
        progress.clear();
        announcedComplete.clear();
        if (sec == null) return;
        announcedComplete.addAll(sec.getStringList("_announced"));
        for (String k : sec.getKeys(false)) {
            if (k.equals("_announced")) continue;
            ConfigurationSection c = sec.getConfigurationSection(k);
            if (c == null) continue;
            Map<String, Integer> m = new HashMap<>();
            for (String t : c.getKeys(false)) m.put(t, c.getInt(t));
            progress.put(k, m);
        }
    }
}
