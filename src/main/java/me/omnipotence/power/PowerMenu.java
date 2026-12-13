package me.omnipotence.power;

import me.omnipotence.OmnipotencePlugin;
import me.omnipotence.Text;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/** The Omnipotent's power menu: pages of every power, filter by category. */
public final class PowerMenu implements Listener {

    private static final int PER_PAGE = 45;

    public static final class Holder implements InventoryHolder {
        final int page;
        final Power.Category category; // null = all
        final List<Power> shown = new ArrayList<>();
        Inventory inv;

        Holder(int page, Power.Category category) {
            this.page = page;
            this.category = category;
        }

        @Override
        public Inventory getInventory() {
            return inv;
        }
    }

    private final OmnipotencePlugin plugin;

    public PowerMenu(OmnipotencePlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player p) {
        open(p, 0, null);
    }

    private void open(Player p, int page, Power.Category cat) {
        PowerManager.State s = plugin.powers().state(p);
        if (s == null || !s.omnipotent) {
            Text.send(p, "<red>Only the Omnipotent can open the power menu.");
            return;
        }
        List<Power> list = new ArrayList<>();
        for (Power pw : plugin.registry().byCategory(cat)) if (!plugin.powers().isDisabledInConfig(pw.id)) list.add(pw);
        int pages = Math.max(1, (list.size() + PER_PAGE - 1) / PER_PAGE);
        page = Math.max(0, Math.min(page, pages - 1));

        Holder h = new Holder(page, cat);
        String title = "<dark_gray>Powers » " + (cat == null ? "<rainbow>All</rainbow>" : cat.color + cat.display)
                + " <dark_gray>(" + (page + 1) + "/" + pages + ")";
        Inventory inv = Bukkit.createInventory(h, 54, Text.mm(title));
        h.inv = inv;

        for (int i = 0; i < PER_PAGE; i++) {
            int idx = page * PER_PAGE + i;
            if (idx >= list.size()) break;
            Power pw = list.get(idx);
            h.shown.add(pw);
            inv.setItem(i, icon(p, s, pw));
        }

        inv.setItem(45, button(Material.ARROW, "<yellow>« Previous page", "<gray>Page " + (page + 1) + " of " + pages));
        inv.setItem(46, button(cat == null ? Material.NETHER_STAR : cat.icon, "<aqua>Category: " + (cat == null ? "<rainbow>All</rainbow>" : cat.color + cat.display),
                "<gray>Left-click: next category", "<gray>Right-click: previous category"));
        inv.setItem(47, button(Material.BARRIER, "<red>Turn off all passives", "<gray>Switch every passive power off."));
        long on = s.enabled.size();
        Power sel = plugin.registry().get(s.selected);
        inv.setItem(49, button(Material.NETHER_STAR, "<rainbow><bold>You are Omnipotent</bold></rainbow>",
                "<gray>Selected power: <white>" + (sel == null ? "none" : sel.name),
                "<gray>Passives on: <green>" + on,
                "<gray>Total powers: <yellow>" + plugin.registry().all().size(),
                "<gray>Time left: <yellow>" + plugin.events().timeLeftText(),
                "",
                "<dark_gray>Left-click a power: toggle / select",
                "<dark_gray>Right-click an active power: ★ favorite",
                "<dark_gray>Shift-click an active power: cast now"));
        List<String> favLines = new ArrayList<>();
        favLines.add("<gray>Swap hands (F) with the Scepter");
        favLines.add("<gray>cycles through these:");
        for (String f : s.favorites) {
            Power fp = plugin.registry().get(f);
            if (fp != null) favLines.add("<yellow>★ <white>" + fp.name);
        }
        inv.setItem(51, button(Material.GOLD_NUGGET, "<gold>Favorites (" + s.favorites.size() + "/9)", favLines.toArray(new String[0])));
        inv.setItem(53, button(Material.ARROW, "<yellow>Next page »", "<gray>Page " + (page + 1) + " of " + pages));

        p.openInventory(inv);
    }

    private ItemStack button(Material m, String name, String... lore) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.displayName(Text.item(name));
        meta.lore(Text.lore(lore));
        meta.addItemFlags(ItemFlag.values());
        it.setItemMeta(meta);
        return it;
    }

    private ItemStack icon(Player p, PowerManager.State s, Power pw) {
        ItemStack it = new ItemStack(pw.icon);
        ItemMeta meta = it.getItemMeta();
        boolean passive = pw.isPassive();
        boolean on = passive && s.enabled.contains(pw.id);
        boolean selected = !passive && pw.id.equals(s.selected);
        boolean fav = s.favorites.contains(pw.id);
        String name = pw.category.color + "<bold>" + pw.name + "</bold>"
                + (on ? " <green>[ON]" : "") + (selected ? " <aqua>[SELECTED]" : "") + (fav ? " <yellow>★" : "");
        meta.displayName(Text.item(name));
        List<String> lore = new ArrayList<>();
        lore.add("<gray>" + pw.description);
        lore.add("");
        lore.add("<dark_gray>" + pw.category.display + " • " + (passive ? "Passive" : "Active"));
        if (!passive) {
            long cd = (long) (pw.cooldownTicks / 20.0 * plugin.powers().cooldownMultiplier(s));
            lore.add("<dark_gray>Cooldown: " + cd + "s");
            long left = plugin.powers().cooldownLeft(p, pw.id);
            if (left > 0) lore.add("<red>Recharging: " + String.format("%.1f", left / 1000.0) + "s");
            lore.add("");
            lore.add("<yellow>Click <gray>to select • <yellow>Right-click <gray>favorite • <yellow>Shift <gray>cast");
        } else {
            lore.add("");
            lore.add(on ? "<green>● ON <gray>— click to turn off" : "<red>● OFF <gray>— click to turn on");
        }
        meta.lore(Text.lore(lore.toArray(new String[0])));
        if (on || selected) meta.setEnchantmentGlintOverride(true);
        meta.addItemFlags(ItemFlag.values());
        it.setItemMeta(meta);
        return it;
    }

    private Power.Category cycle(Power.Category cur, int dir) {
        Power.Category[] all = Power.Category.values();
        int idx = cur == null ? -1 : cur.ordinal();
        idx += dir;
        if (idx >= all.length) return null;
        if (idx < -1) idx = all.length - 1;
        return idx == -1 ? null : all[idx];
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof Holder h)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getClickedInventory() == null || e.getClickedInventory() != e.getView().getTopInventory()) return;
        PowerManager.State s = plugin.powers().state(p);
        if (s == null || !s.omnipotent) { p.closeInventory(); return; }
        int slot = e.getRawSlot();
        ClickType click = e.getClick();

        if (slot < PER_PAGE) {
            if (slot >= h.shown.size()) return;
            Power pw = h.shown.get(slot);
            if (pw.isPassive()) {
                plugin.powers().toggle(p, pw);
                p.playSound(p.getLocation(), s.enabled.contains(pw.id) ? Sound.BLOCK_BEACON_ACTIVATE : Sound.BLOCK_BEACON_DEACTIVATE, 0.6f, 1.5f);
            } else if (click.isShiftClick()) {
                s.selected = pw.id;
                p.closeInventory();
                plugin.powers().cast(p, pw.id);
                return;
            } else if (click.isRightClick()) {
                if (!s.favorites.remove(pw.id)) {
                    if (s.favorites.size() >= 9) s.favorites.remove(0);
                    s.favorites.add(pw.id);
                }
                p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.6f, 1.4f);
            } else {
                s.selected = pw.id;
                p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.6f, 1.2f);
                Text.actionBar(p, "<aqua>Selected: <white>" + pw.name);
            }
            open(p, h.page, h.category);
            return;
        }
        switch (slot) {
            case 45 -> open(p, h.page - 1, h.category);
            case 53 -> open(p, h.page + 1, h.category);
            case 46 -> open(p, 0, cycle(h.category, click.isRightClick() ? -1 : 1));
            case 47 -> { plugin.powers().disableAllPassives(p); open(p, h.page, h.category); }
            default -> { }
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getInventory().getHolder() instanceof Holder) e.setCancelled(true);
    }
}
