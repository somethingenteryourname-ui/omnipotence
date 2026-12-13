package me.omnipotence;

import me.omnipotence.power.Power;
import me.omnipotence.power.PowerManager;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Power Mode: press F with the Scepter and your hotbar turns into your 8 equipped powers.
 * Press 1-8 to use them instantly. Press F again to get your normal hotbar back.
 */
public final class PowerBar implements Listener {

    private static final int MODE_SLOT = 8;

    private final OmnipotencePlugin plugin;
    private final Map<UUID, ItemStack[]> stored = new HashMap<>();

    public PowerBar(OmnipotencePlugin plugin) {
        this.plugin = plugin;
    }

    public boolean inMode(Player p) {
        return stored.containsKey(p.getUniqueId());
    }

    public void enter(Player p) {
        PowerManager.State s = plugin.powers().state(p);
        if (s == null || !s.omnipotent || inMode(p)) return;
        ItemStack[] keep = new ItemStack[9];
        for (int i = 0; i < 9; i++) {
            ItemStack it = p.getInventory().getItem(i);
            keep[i] = it == null ? null : it.clone();
        }
        stored.put(p.getUniqueId(), keep);
        fill(p, s);
        p.getInventory().setHeldItemSlot(MODE_SLOT);
        p.playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 0.7f, 1.6f);
        Text.title(p, "", "<rainbow><bold>POWER MODE</bold></rainbow> <gray>— press <yellow>1-8</yellow><gray>, <yellow>F</yellow> <gray>to leave", 0, 30, 10);
    }

    public void exit(Player p) {
        ItemStack[] keep = stored.remove(p.getUniqueId());
        if (keep == null) return;
        for (int i = 0; i < 9; i++) p.getInventory().setItem(i, keep[i]);
        Items.removeAll(p, Items::isPowerIcon);
        p.playSound(p.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, 0.7f, 1.6f);
    }

    public void exitAll() {
        for (Player p : Bukkit.getOnlinePlayers()) exit(p);
    }

    private void fill(Player p, PowerManager.State s) {
        for (int i = 0; i < 8; i++) {
            Power pw = plugin.registry().get(s.loadout[i]);
            if (pw == null || plugin.powers().isDisabledInConfig(pw.id)) {
                p.getInventory().setItem(i, Items.emptySlot(i));
                continue;
            }
            ItemStack icon = Items.powerIcon(pw, i, pw.isForm() && s.enabled.contains(pw.id));
            p.getInventory().setItem(i, icon);
            long left = plugin.powers().cooldownLeft(p, pw.id);
            if (left > 0) p.setCooldown(icon, (int) (left / 50));
        }
        p.getInventory().setItem(MODE_SLOT, Items.modeItem());
    }

    /** Rebuilds the icons (after equipping something or switching a form on/off). */
    public void refresh(Player p) {
        PowerManager.State s = plugin.powers().state(p);
        if (s == null || !inMode(p)) return;
        fill(p, s);
    }

    public void showCooldown(Player p, Power pw, int ticks) {
        if (ticks > 0 && inMode(p)) p.setCooldown(Items.powerIcon(pw, 0, false), ticks);
    }

    // ---------------- keys ----------------

    @EventHandler(priority = EventPriority.LOW)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        if (inMode(p)) {
            e.setCancelled(true);
            exit(p);
            return;
        }
        if (Items.isScepter(p.getInventory().getItemInMainHand()) || Items.isScepter(p.getInventory().getItemInOffHand())) {
            e.setCancelled(true);
            if (plugin.events().isOmnipotent(p)) enter(p);
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onHotkey(PlayerItemHeldEvent e) {
        Player p = e.getPlayer();
        if (!inMode(p)) return;
        int slot = e.getNewSlot();
        if (slot == MODE_SLOT) return;
        e.setCancelled(true);
        PowerManager.State s = plugin.powers().state(p);
        if (s == null) { exit(p); return; }
        String id = s.loadout[slot];
        // empty slot, or sneaking: open the picker for exactly this slot
        if (id == null || p.isSneaking()) {
            plugin.menu().categories(p, slot);
            return;
        }
        plugin.powers().cast(p, id);
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onUse(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || !inMode(e.getPlayer())) return;
        Action a = e.getAction();
        if (a != Action.RIGHT_CLICK_AIR && a != Action.RIGHT_CLICK_BLOCK) return;
        if (!Items.isPowerIcon(e.getItem())) return;
        e.setCancelled(true);
        plugin.menu().open(e.getPlayer());
    }

    @EventHandler(ignoreCancelled = true)
    public void onClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p) || !inMode(p)) return;
        boolean hotbar = e.getClickedInventory() != null && e.getClickedInventory().getType() == InventoryType.PLAYER
                && e.getSlot() >= 0 && e.getSlot() < 9;
        if (hotbar || e.getHotbarButton() >= 0 || Items.isPowerIcon(e.getCurrentItem()) || Items.isPowerIcon(e.getCursor())
                || e.getClick() == org.bukkit.event.inventory.ClickType.SWAP_OFFHAND) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrag(InventoryDragEvent e) {
        if (!(e.getWhoClicked() instanceof Player p) || !inMode(p)) return;
        for (int raw : e.getRawSlots()) {
            int slot = e.getView().convertSlot(raw);
            if (e.getView().getInventory(raw) != null && e.getView().getInventory(raw).getType() == InventoryType.PLAYER && slot < 9) {
                e.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) {
        if (Items.isPowerIcon(e.getItemDrop().getItemStack())) e.setCancelled(true);
    }

    /** Called from the death handler: give back the real hotbar as drops (or keep it with keepInventory). */
    public void onDeath(Player p, PlayerDeathEvent e) {
        ItemStack[] keep = stored.remove(p.getUniqueId());
        e.getDrops().removeIf(Items::isPowerIcon);
        if (keep == null) return;
        if (e.getKeepInventory()) {
            Bukkit.getScheduler().runTask(plugin, () -> {
                for (int i = 0; i < 9; i++) p.getInventory().setItem(i, keep[i]);
                Items.removeAll(p, Items::isPowerIcon);
            });
        } else {
            for (ItemStack it : keep) if (it != null && !Items.isSpecial(it)) e.getDrops().add(it);
            Items.removeAll(p, Items::isPowerIcon);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        if (stored.containsKey(p.getUniqueId())) exit(p);
        else Items.removeAll(p, Items::isPowerIcon);
    }

    public void start() {
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (UUID id : new ArrayList<>(stored.keySet())) {
                Player p = Bukkit.getPlayer(id);
                if (p == null) continue;
                if (!plugin.events().isOmnipotent(p)) { exit(p); continue; }
                if (p.getInventory().getHeldItemSlot() != MODE_SLOT) p.getInventory().setHeldItemSlot(MODE_SLOT);
                Text.actionBar(p, "<rainbow>⚡ POWER MODE</rainbow> <gray>| <yellow>1-8</yellow> <gray>use | <yellow>Sneak+1-8</yellow> <gray>change slot | <yellow>F</yellow> <gray>exit");
            }
        }, 20L, 20L);
    }

    // ---------------- saving (so a crash never eats someone's hotbar) ----------------

    public void save(ConfigurationSection sec) {
        for (Map.Entry<UUID, ItemStack[]> e : stored.entrySet()) {
            List<ItemStack> list = new ArrayList<>();
            for (ItemStack it : e.getValue()) list.add(it);
            sec.set(e.getKey().toString(), list);
        }
    }

    public void load(ConfigurationSection sec) {
        stored.clear();
        if (sec == null) return;
        for (String k : sec.getKeys(false)) {
            List<?> list = sec.getList(k);
            if (list == null) continue;
            ItemStack[] arr = new ItemStack[9];
            for (int i = 0; i < Math.min(9, list.size()); i++) arr[i] = list.get(i) instanceof ItemStack it ? it : null;
            try {
                UUID id = UUID.fromString(k);
                stored.put(id, arr);
                Player p = Bukkit.getPlayer(id);
                if (p != null) exit(p);
            } catch (IllegalArgumentException ignored) { }
        }
    }
}
