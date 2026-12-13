package me.omnipotence;

import me.omnipotence.power.Power;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashMap;

/** Builds the special items: Scepter, Power Shards, Godslayer Sigil. */
public final class Items {

    private Items() {}

    private static Keys keys() {
        return OmnipotencePlugin.get().keys();
    }

    /** Uses a look from the Omnipotence resource pack (when custom models are switched on). */
    public static void model(ItemMeta m, String path) {
        if (OmnipotencePlugin.get().getConfig().getBoolean("resource-pack.custom-models", true)) {
            m.setItemModel(new org.bukkit.NamespacedKey("omnipotence", path));
        }
    }

    public static void tooltip(ItemMeta m) {
        if (OmnipotencePlugin.get().getConfig().getBoolean("resource-pack.custom-models", true)) {
            m.setTooltipStyle(new org.bukkit.NamespacedKey("omnipotence", "divine"));
        }
    }

    /** Wraps a long description onto several lore lines. */
    public static String[] wrap(String text, int width) {
        java.util.List<String> lines = new java.util.ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (String w : text.split(" ")) {
            if (cur.length() + w.length() + 1 > width && cur.length() > 0) { lines.add(cur.toString()); cur.setLength(0); }
            if (cur.length() > 0) cur.append(' ');
            cur.append(w);
        }
        if (cur.length() > 0) lines.add(cur.toString());
        return lines.toArray(new String[0]);
    }

    /** The icon for a power: used in Power Mode, the menu and the dialog. */
    public static ItemStack powerIcon(Power pw, int slot, boolean on) {
        ItemStack it = new ItemStack(pw.icon);
        ItemMeta m = it.getItemMeta();
        m.displayName(Text.item((slot >= 0 ? "<white>[" + (slot + 1) + "] " : "") + pw.category.color + "<bold>" + pw.name
                + (on ? " <green>[ON]" : "")));
        java.util.List<String> lore = new java.util.ArrayList<>();
        for (String l : wrap(pw.description, 36)) lore.add("<gray>" + l);
        lore.add("");
        lore.add("<dark_gray>" + pw.category.display + " • " + (pw.isForm() ? "Form (on/off)" : "Cooldown " + pw.cooldownTicks / 20 + "s"));
        if (slot >= 0) {
            lore.add("<yellow>Press " + (slot + 1) + " <gray>to " + (pw.isForm() ? "switch it on/off" : "use it"));
            lore.add("<yellow>Sneak + " + (slot + 1) + " <gray>to swap in a different power");
        }
        m.lore(Text.lore(lore.toArray(new String[0])));
        m.setEnchantmentGlintOverride(on);
        model(m, "power/" + pw.id);
        tooltip(m);
        Keys.setString(m, keys().powerIcon, pw.id);
        var cd = m.getUseCooldown();
        cd.setCooldownSeconds(1f);
        cd.setCooldownGroup(new org.bukkit.NamespacedKey("omnipotence", "cd/" + pw.id));
        m.setUseCooldown(cd);
        it.setItemMeta(m);
        return it;
    }

    public static ItemStack emptySlot(int slot) {
        ItemStack it = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta m = it.getItemMeta();
        m.displayName(Text.item("<dark_gray>[" + (slot + 1) + "] <gray>Empty slot"));
        m.lore(Text.lore("<yellow>Press " + (slot + 1) + " <gray>to choose a power for this slot."));
        model(m, "empty_slot");
        Keys.setString(m, keys().powerIcon, "");
        it.setItemMeta(m);
        return it;
    }

    public static ItemStack modeItem() {
        ItemStack it = new ItemStack(Material.NETHER_STAR);
        ItemMeta m = it.getItemMeta();
        m.displayName(Text.item("<rainbow><bold>POWER MODE</bold></rainbow>"));
        m.lore(Text.lore("<yellow>1-8</yellow> <gray>use the power in that slot",
                "<yellow>Sneak + 1-8</yellow> <gray>choose a different power for that slot",
                "<yellow>Right-click</yellow> <gray>open the power menu",
                "<yellow>F</yellow> <gray>leave Power Mode (get your hotbar back)"));
        m.setEnchantmentGlintOverride(true);
        model(m, "scepter");
        tooltip(m);
        Keys.setString(m, keys().powerIcon, "mode");
        it.setItemMeta(m);
        return it;
    }

    public static boolean isPowerIcon(ItemStack it) {
        return Keys.has(it, keys().powerIcon);
    }

    public static ItemStack tracker() {
        ItemStack it = new ItemStack(Material.COMPASS);
        ItemMeta m = it.getItemMeta();
        m.displayName(Text.item("<rainbow><bold>God Tracker</bold></rainbow>"));
        m.lore(Text.lore("<gray>Points to the Omnipotent.", "<gray>Hold it to see how far away they are."));
        m.setEnchantmentGlintOverride(true);
        m.getPersistentDataContainer().set(keys().tracker, PersistentDataType.BYTE, (byte) 1);
        it.setItemMeta(m);
        return it;
    }

    public static boolean isTracker(ItemStack it) {
        return Keys.has(it, keys().tracker);
    }

    public static ItemStack scepter() {
        ItemStack it = new ItemStack(Material.NETHER_STAR);
        ItemMeta m = it.getItemMeta();
        m.displayName(Text.item("<rainbow><bold>Scepter of Omnipotence</bold></rainbow>"));
        m.lore(Text.lore(
                "<gray>The power of a god, in your hand.",
                "",
                "<yellow>Right-click</yellow> <gray>open the power menu",
                "<yellow>Swap hands (F)</yellow> <gray>enter Power Mode",
                "<gray>(then <yellow>1-8</yellow> <gray>use your equipped powers)"));
        m.setEnchantmentGlintOverride(true);
        model(m, "scepter");
        tooltip(m);
        m.getPersistentDataContainer().set(keys().scepter, PersistentDataType.BYTE, (byte) 1);
        it.setItemMeta(m);
        return it;
    }

    public static boolean isScepter(ItemStack it) {
        return Keys.has(it, keys().scepter);
    }

    public static ItemStack shard(Power power) {
        ItemStack it = new ItemStack(Material.AMETHYST_SHARD);
        ItemMeta m = it.getItemMeta();
        m.displayName(Text.item("<light_purple><bold>Divine Shard:</bold> <white>" + power.name));
        m.lore(Text.lore(
                "<gray>A fragment of the shattered Omnipotent.",
                "<dark_gray>" + power.description,
                "",
                "<yellow>Right-click</yellow> <gray>to use this power"));
        m.setEnchantmentGlintOverride(true);
        model(m, "power/" + power.id);
        tooltip(m);
        Keys.setString(m, keys().shard, power.id);
        it.setItemMeta(m);
        return it;
    }

    public static String shardPower(ItemStack it) {
        return Keys.getString(it, keys().shard);
    }

    public static ItemStack sigil() {
        ItemStack it = new ItemStack(Material.NETHERITE_UPGRADE_SMITHING_TEMPLATE);
        ItemMeta m = it.getItemMeta();
        m.displayName(Text.item("<gradient:#ff4040:#ffd640:#40ff70:#40c8ff:#c040ff><bold>Godslayer Sigil</bold></gradient>"));
        m.lore(Text.lore(
                "<gray>Only one can ever exist.",
                "",
                "<gray>Put it in a <white>Smithing Table</white> with",
                "<white>any weapon</white> <gray>and a <white>Netherite Ingot</white>",
                "<gray>to forge the <rainbow>Omnipotent Killer</rainbow><gray>."));
        m.setEnchantmentGlintOverride(true);
        model(m, "sigil");
        tooltip(m);
        m.getPersistentDataContainer().set(keys().sigil, PersistentDataType.BYTE, (byte) 1);
        it.setItemMeta(m);
        return it;
    }

    public static boolean isSigil(ItemStack it) {
        return Keys.has(it, keys().sigil);
    }

    public static boolean isKiller(ItemStack it) {
        return Keys.has(it, keys().killer);
    }

    public static boolean isSpecial(ItemStack it) {
        return isScepter(it) || shardPower(it) != null || isPowerIcon(it);
    }

    /** Gives an item, dropping it at the player's feet if their inventory is full. */
    public static void give(Player p, ItemStack it) {
        HashMap<Integer, ItemStack> left = p.getInventory().addItem(it);
        for (ItemStack l : left.values()) p.getWorld().dropItemNaturally(p.getLocation(), l);
    }

    public static void removeAll(Player p, java.util.function.Predicate<ItemStack> test) {
        ItemStack[] contents = p.getInventory().getContents();
        for (int i = 0; i < contents.length; i++) {
            if (contents[i] != null && test.test(contents[i])) p.getInventory().setItem(i, null);
        }
    }

    public static boolean hasItem(Player p, java.util.function.Predicate<ItemStack> test) {
        for (ItemStack it : p.getInventory().getContents()) if (it != null && test.test(it)) return true;
        return false;
    }
}
