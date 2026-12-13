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

    public static ItemStack scepter() {
        ItemStack it = new ItemStack(Material.NETHER_STAR);
        ItemMeta m = it.getItemMeta();
        m.displayName(Text.item("<rainbow><bold>Scepter of Omnipotence</bold></rainbow>"));
        m.lore(Text.lore(
                "<gray>The power of a god, in your hand.",
                "",
                "<yellow>Right-click</yellow> <gray>cast your selected power",
                "<yellow>Sneak + Right-click</yellow> <gray>open the power menu",
                "<yellow>Swap hands (F)</yellow> <gray>cycle your favorite powers"));
        m.setEnchantmentGlintOverride(true);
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
        return isScepter(it) || shardPower(it) != null;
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
