package me.omnipotence;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

/** All the NamespacedKeys the plugin uses for items, entities and recipes. */
public final class Keys {

    public final NamespacedKey scepter;
    public final NamespacedKey shard;
    public final NamespacedKey sigil;
    public final NamespacedKey killer;
    public final NamespacedKey killerEvent;
    public final NamespacedKey minion;
    public final NamespacedKey thrown;
    public final NamespacedKey boom;
    public final NamespacedKey vanish;
    public final NamespacedKey powerIcon;
    public final NamespacedKey tracker;
    public final NamespacedKey sigilRecipe;
    public final NamespacedKey killerRecipe;
    public final NamespacedKey killerProjectile;

    public Keys(OmnipotencePlugin plugin) {
        scepter = new NamespacedKey(plugin, "scepter");
        shard = new NamespacedKey(plugin, "shard");
        sigil = new NamespacedKey(plugin, "sigil");
        killer = new NamespacedKey(plugin, "killer");
        killerEvent = new NamespacedKey(plugin, "killer_event");
        minion = new NamespacedKey(plugin, "minion");
        thrown = new NamespacedKey(plugin, "thrown");
        boom = new NamespacedKey(plugin, "boom");
        vanish = new NamespacedKey(plugin, "vanish");
        powerIcon = new NamespacedKey(plugin, "power_icon");
        tracker = new NamespacedKey(plugin, "tracker");
        sigilRecipe = new NamespacedKey(plugin, "godslayer_sigil");
        killerRecipe = new NamespacedKey(plugin, "omnipotent_killer");
        killerProjectile = new NamespacedKey(plugin, "killer_projectile");
    }

    public static boolean has(ItemStack item, NamespacedKey key) {
        if (item == null || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer().has(key);
    }

    public static String getString(ItemStack item, NamespacedKey key) {
        if (item == null || !item.hasItemMeta()) return null;
        return item.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
    }

    public static void setString(ItemMeta meta, NamespacedKey key, String value) {
        meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, value);
    }

    public static void tag(Entity e, NamespacedKey key, String value) {
        e.getPersistentDataContainer().set(key, PersistentDataType.STRING, value);
    }

    public static String tagOf(Entity e, NamespacedKey key) {
        return e.getPersistentDataContainer().get(key, PersistentDataType.STRING);
    }

    public static boolean tagged(Entity e, NamespacedKey key) {
        return e.getPersistentDataContainer().has(key);
    }
}
