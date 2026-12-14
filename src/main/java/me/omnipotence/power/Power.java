package me.omnipotence.power;

import org.bukkit.Material;
import org.bukkit.entity.Player;

/** One power. Passives are toggled on/off; actives are cast with the Scepter. */
public final class Power {

    /** FORM = a transformation you switch on and off. ACTIVE = cast it and it happens. */
    public enum Kind { FORM, ACTIVE }

    public enum Category {
        FORMS("Forms", Material.TOTEM_OF_UNDYING, "<gold>"),
        ABILITIES("Abilities", Material.GOLDEN_PICKAXE, "<#ffd27a>"),
        DESTRUCTION("Destruction", Material.TNT, "<red>"),
        ELEMENTS("Elements", Material.BLAZE_POWDER, "<#ff8a3d>"),
        TELEKINESIS("Telekinesis", Material.ENDER_EYE, "<light_purple>"),
        MOVEMENT("Movement", Material.FEATHER, "<aqua>"),
        SUMMONS("Summons", Material.SKELETON_SKULL, "<dark_green>"),
        REALITY("Reality & Time", Material.CLOCK, "<green>"),
        MIND("Mind", Material.SCULK_SHRIEKER, "<dark_purple>"),
        DIVINE("Divine", Material.BEACON, "<yellow>"),
        COSMIC("Cosmic", Material.END_CRYSTAL, "<#7fa8ff>"),
        NECROMANCY("Necromancy & Blood", Material.WITHER_SKELETON_SKULL, "<#c4313b>"),
        NATURE("Nature & Beasts", Material.OAK_SAPLING, "<#5fd35f>"),
        SHADOW("Shadow", Material.BLACK_CANDLE, "<#8a7ca8>"),
        ARCANE("Arcane", Material.ENCHANTED_BOOK, "<#d07cff>"),
        CHAOS("Chaos & Tricks", Material.FIREWORK_STAR, "<#ff6fb1>"),
        WEAPONS("Weapon Master", Material.NETHERITE_SWORD, "<#c0c7d6>");

        public final String display;
        public final Material icon;
        public final String color;

        Category(String display, Material icon, String color) {
            this.display = display;
            this.icon = icon;
            this.color = color;
        }
    }

    @FunctionalInterface public interface Cast { boolean run(Player p); }
    @FunctionalInterface public interface Hook { void run(Player p); }
    @FunctionalInterface public interface Tick { void run(Player p, long tick); }

    public final String id;
    public final String name;
    public final Material icon;
    public final Kind kind;
    public final Category category;
    public final String description;
    public int cooldownTicks;

    Cast cast;
    Hook onEnable;
    Hook onDisable;
    Tick tick;
    int tickEvery = 10;

    private Power(String id, String name, Material icon, Kind kind, Category category, String description) {
        this.id = id;
        this.name = name;
        this.icon = icon;
        this.kind = kind;
        this.category = category;
        this.description = description;
    }

    public static Power form(String id, String name, Material icon, String description) {
        return new Power(id, name, icon, Kind.FORM, Category.FORMS, description);
    }

    /** A useful always-on ability you switch on/off (its own page in the menu). */
    public static Power ability(String id, String name, Material icon, String description) {
        return new Power(id, name, icon, Kind.FORM, Category.ABILITIES, description);
    }

    public static Power active(String id, String name, Material icon, Category cat, int cooldownSeconds,
                               String description, Cast cast) {
        Power p = new Power(id, name, icon, Kind.ACTIVE, cat, description);
        p.cooldownTicks = cooldownSeconds * 20;
        p.cast = cast;
        return p;
    }

    public Power enable(Hook h) { this.onEnable = h; return this; }
    public Power disable(Hook h) { this.onDisable = h; return this; }
    public Power tick(int every, Tick t) { this.tickEvery = Math.max(1, every); this.tick = t; return this; }

    public boolean isForm() { return kind == Kind.FORM; }
}
