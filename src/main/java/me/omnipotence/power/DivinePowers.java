package me.omnipotence.power;

import me.omnipotence.Fx;
import me.omnipotence.OmnipotencePlugin;
import me.omnipotence.Text;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;

import static me.omnipotence.power.Power.Category.DIVINE;

final class DivinePowers {

    private DivinePowers() {}

    private static void heal(LivingEntity e) {
        if (e instanceof Player pl && OmnipotencePlugin.get().powers().isWounded(pl)) return;
        AttributeInstance max = e.getAttribute(Attribute.MAX_HEALTH);
        e.setHealth(max == null ? 20 : max.getValue());
        e.setFireTicks(0);
        for (PotionEffect pe : new ArrayList<>(e.getActivePotionEffects())) {
            PotionEffectType t = pe.getType();
            if (t.equals(PotionEffectType.POISON) || t.equals(PotionEffectType.WITHER) || t.equals(PotionEffectType.SLOWNESS)
                    || t.equals(PotionEffectType.WEAKNESS) || t.equals(PotionEffectType.BLINDNESS) || t.equals(PotionEffectType.NAUSEA)
                    || t.equals(PotionEffectType.DARKNESS) || t.equals(PotionEffectType.HUNGER) || t.equals(PotionEffectType.MINING_FATIGUE)) {
                e.removePotionEffect(t);
            }
        }
        e.getWorld().spawnParticle(Particle.HEART, e.getLocation().add(0, 2, 0), 6, 0.4, 0.3, 0.4, 0);
    }

    static void register(PowerRegistry r) {

        r.add(Power.active("full_heal", "Divine Restoration", Material.GOLDEN_APPLE, DIVINE, 10,
                "Fully heal yourself and remove all bad effects.", p -> {
                    if (OmnipotencePlugin.get().powers().isWounded(p)) {
                        Text.actionBar(p, "<red>A divine wound stops you from healing!");
                        return true;
                    }
                    heal(p);
                    Fx.sound(p.getLocation(), Sound.ITEM_TOTEM_USE, 1f, 1.5f);
                    p.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, p.getLocation().add(0, 1, 0), 60, 0.5, 1, 0.5, 0.3);
                    return true;
                }));

        r.add(Power.active("mass_heal", "Mercy", Material.GLISTERING_MELON_SLICE, DIVINE, 20,
                "Heal every player within 30 blocks (if you're feeling nice).", p -> {
                    for (LivingEntity e : Fx.nearby(p.getLocation(), 30, null)) if (e instanceof Player) heal(e);
                    Fx.sound(p.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 2f, 2f);
                    return true;
                }));

        r.add(Power.active("bless", "Blessing", Material.EXPERIENCE_BOTTLE, DIVINE, 10,
                "Bless a player with strength, speed and regeneration for a minute.", p -> {
                    LivingEntity e = Fx.targetEntity(p, 60);
                    if (!(e instanceof Player pl)) return false;
                    Fx.effect(pl, PotionEffectType.STRENGTH, 1200, 1);
                    Fx.effect(pl, PotionEffectType.SPEED, 1200, 1);
                    Fx.effect(pl, PotionEffectType.REGENERATION, 1200, 1);
                    Fx.effect(pl, PotionEffectType.RESISTANCE, 1200, 0);
                    pl.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, pl.getLocation().add(0, 1, 0), 50, 0.4, 1, 0.4, 0.3);
                    Text.title(pl, "<gold><bold>BLESSED", "<gray>The Omnipotent smiles upon you", 5, 40, 10);
                    return true;
                }));

        r.add(Power.active("xp_shower", "Wisdom Shower", Material.EXPERIENCE_BOTTLE, DIVINE, 30,
                "Rain experience orbs from the sky.", p -> {
                    Location t = Fx.targetLoc(p, 60);
                    Fx.repeat(20, 2, i -> {
                        for (int k = 0; k < 3; k++) {
                            Location l = Fx.randomAround(t, 6).add(0, 8, 0);
                            l.getWorld().spawn(l, ExperienceOrb.class, o -> o.setExperience(10));
                        }
                    });
                    return true;
                }));

        r.add(Power.active("feast", "Manna from Heaven", Material.CAKE, DIVINE, 30,
                "Food rains down from the sky.", p -> {
                    Location t = Fx.targetLoc(p, 60);
                    Material[] food = {Material.COOKED_BEEF, Material.BREAD, Material.GOLDEN_CARROT, Material.COOKED_PORKCHOP, Material.PUMPKIN_PIE, Material.APPLE};
                    Fx.repeat(20, 2, i -> {
                        Location l = Fx.randomAround(t, 6).add(0, 8, 0);
                        l.getWorld().dropItemNaturally(l, new ItemStack(food[Fx.rng().nextInt(food.length)]));
                    });
                    return true;
                }));

        r.add(Power.active("divine_repair", "Divine Repair", Material.ANVIL, DIVINE, 30,
                "Repair everything in your inventory.", p -> {
                    for (ItemStack it : p.getInventory().getContents()) {
                        if (it == null || !it.hasItemMeta()) continue;
                        ItemMeta m = it.getItemMeta();
                        if (m instanceof Damageable d && d.hasDamage()) { d.setDamage(0); it.setItemMeta(m); }
                    }
                    Fx.sound(p.getLocation(), Sound.BLOCK_ANVIL_USE, 1.5f, 1.2f);
                    return true;
                }));

        r.add(Power.active("illusion", "Mirror Images", Material.ARMOR_STAND, DIVINE, 20,
                "Turn invisible and leave four copies of yourself behind.", p -> {
                    Fx.effect(p, PotionEffectType.INVISIBILITY, 200, 0);
                    List<ArmorStand> copies = new ArrayList<>();
                    ItemStack head = new ItemStack(Material.PLAYER_HEAD);
                    SkullMeta sm = (SkullMeta) head.getItemMeta();
                    sm.setOwningPlayer(p);
                    head.setItemMeta(sm);
                    for (int i = 0; i < 4; i++) {
                        Location l = Fx.ground(Fx.randomAround(p.getLocation(), 4));
                        l.setDirection(p.getLocation().getDirection());
                        copies.add(l.getWorld().spawn(l, ArmorStand.class, a -> {
                            a.setArms(true);
                            a.setBasePlate(false);
                            a.setItem(EquipmentSlot.HEAD, head.clone());
                            ItemStack[] armor = p.getInventory().getArmorContents();
                            if (armor.length == 4) {
                                if (armor[2] != null) a.setItem(EquipmentSlot.CHEST, armor[2].clone());
                                if (armor[1] != null) a.setItem(EquipmentSlot.LEGS, armor[1].clone());
                                if (armor[0] != null) a.setItem(EquipmentSlot.FEET, armor[0].clone());
                            }
                            a.setItem(EquipmentSlot.HAND, p.getInventory().getItemInMainHand().clone());
                            a.setInvulnerable(true);
                            a.setPersistent(false);
                        }));
                        l.getWorld().spawnParticle(Particle.CLOUD, l.clone().add(0, 1, 0), 15, 0.3, 0.6, 0.3, 0.02);
                    }
                    Fx.sound(p.getLocation(), Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 2f, 1f);
                    Fx.later(200, () -> {
                        for (ArmorStand a : copies) {
                            if (!a.isValid()) continue;
                            a.getWorld().spawnParticle(Particle.CLOUD, a.getLocation().add(0, 1, 0), 15, 0.3, 0.6, 0.3, 0.02);
                            a.remove();
                        }
                    });
                    return true;
                }));

        r.add(Power.active("rainbow_beam", "Rainbow Beam", Material.PRISMARINE_SHARD, DIVINE, 1,
                "A harmless, beautiful rainbow beam. Just to show off.", p -> {
                    Fx.repeat(20, 1, i -> Fx.beam(p, 80, 0.6, false, l -> Fx.dust(l, Fx.rainbow(l.distance(p.getEyeLocation()) / 25.0 + i / 20.0), 1.8f, 1, 0.05)));
                    Fx.sound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 2f, 1.5f);
                    return true;
                }));

        r.add(Power.active("divine_announcement", "Voice of God", Material.GOAT_HORN, DIVINE, 30,
                "Shake the whole server with your presence.", p -> {
                    Text.titleAll("<rainbow><bold>BOW BEFORE " + Text.esc(p.getName().toUpperCase()), "<gray>The Omnipotent has spoken", 10, 60, 20);
                    for (Player o : Bukkit.getOnlinePlayers()) {
                        o.playSound(o.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 1f, 0.5f);
                        if (!o.equals(p)) Fx.quietEffect(o, PotionEffectType.NAUSEA, 100, 0);
                    }
                    return true;
                }));

        r.add(Power.active("smite_all", "Judgement", Material.TRIDENT, DIVINE, 120,
                "Strike every other player in your world with lightning.", p -> {
                    int n = 0;
                    for (Player o : p.getWorld().getPlayers()) {
                        if (o.equals(p)) continue;
                        Fx.lightning(o.getLocation(), p);
                        n++;
                    }
                    if (n > 0) Text.broadcast("<yellow>⚡ <white>" + Text.esc(p.getName()) + " <yellow>passed judgement on " + n + " players.");
                    return n > 0;
                }));

        r.add(Power.active("supernova", "Supernova", Material.SHROOMLIGHT, DIVINE, 60,
                "Charge up, then explode like a dying star.", p -> {
                    Location c = p.getLocation();
                    Fx.sound(c, Sound.BLOCK_BEACON_ACTIVATE, 4f, 0.5f);
                    Fx.repeat(41, 1, i -> {
                        Location at = p.getLocation().add(0, 1, 0);
                        if (i < 40) {
                            double rad = 10 - i * 0.24;
                            for (int k = 0; k < 16; k++) {
                                double a = k * Math.PI / 8 + i * 0.2;
                                Fx.dust(at.clone().add(Math.cos(a) * rad, Math.sin(i * 0.3) * 2, Math.sin(a) * rad), Fx.rainbow(k / 16.0), 2f, 1, 0);
                            }
                            return;
                        }
                        Fx.explode(at, Fx.clampPower(30), true, p);
                        for (int k = 0; k < 12; k++) {
                            double a = Math.PI * 2 * k / 12;
                            Fx.explode(at.clone().add(Math.cos(a) * 11, 0, Math.sin(a) * 11), 6f, true, p);
                        }
                        at.getWorld().spawnParticle(Particle.END_ROD, at, 600, 0.5, 0.5, 0.5, 1.5);
                        at.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, at, 8, 5, 3, 5, 0);
                        for (LivingEntity e : Fx.nearby(at, 22, p)) { Fx.damage(e, 30, p); Fx.knock(e, at, 3, 1.4); }
                    });
                    return true;
                }));

        r.add(Power.active("item_vacuum", "Item Vacuum", Material.HOPPER, DIVINE, 10,
                "Pull every dropped item within 60 blocks to you.", p -> {
                    int n = 0;
                    for (Entity e : p.getNearbyEntities(60, 60, 60)) {
                        if (e instanceof Item) { e.teleport(p.getLocation()); n++; }
                    }
                    Text.actionBar(p, "<aqua>Pulled " + n + " items.");
                    return true;
                }));

        r.add(Power.active("divine_dome", "Divine Dome", Material.LIGHT_BLUE_STAINED_GLASS, DIVINE, 25,
                "Surround yourself with a protective glass dome (15s).", p -> {
                    Location c = p.getLocation();
                    for (Block b : Fx.sphere(c, 7, true)) {
                        if (b.getY() < c.getBlockY() - 1) continue;
                        if (b.getType().isAir() || b.isReplaceable())
                            OmnipotencePlugin.get().tempBlocks().set(b, Material.LIGHT_BLUE_STAINED_GLASS, 15);
                    }
                    Fx.sound(c, Sound.BLOCK_BEACON_ACTIVATE, 2f, 1.5f);
                    return true;
                }));

        r.add(Power.active("ascension", "Ascension", Material.END_CRYSTAL, DIVINE, 60,
                "Rise into the sky on a pillar of rainbow light as the whole server watches.", p -> {
                    Text.broadcast("<rainbow><bold>" + Text.esc(p.getName()) + " ASCENDS</bold></rainbow>");
                    Fx.effect(p, PotionEffectType.LEVITATION, 60, 3);
                    Location base = p.getLocation();
                    Fx.repeat(80, 1, i -> {
                        for (int y = 0; y < 40; y += 2) Fx.dust(base.clone().add(0, y, 0), Fx.rainbow(y / 40.0 + i / 30.0), 3f, 2, 0.8);
                        if (i % 10 == 0) Fx.sound(base, Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 4f, 0.5f + i / 100f);
                    });
                    Fx.later(80, () -> { if (p.isOnline()) p.setVelocity(new Vector(0, 0, 0)); heal(p); });
                    return true;
                }));
    }
}
