package me.omnipotence.power;

import me.omnipotence.Fx;
import me.omnipotence.OmnipotencePlugin;
import me.omnipotence.Text;
import org.bukkit.Color;
import org.bukkit.DyeColor;
import org.bukkit.FireworkEffect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Firework;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Pig;
import org.bukkit.entity.Player;
import org.bukkit.entity.Sheep;
import org.bukkit.entity.Wolf;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static me.omnipotence.power.Spells.CHAOS;

/** Randomness, pranks and pure chaos. */
final class ChaosPowers {

    private ChaosPowers() {}

    private static final List<String> NO_WILD = List.of("wild_magic", "dice_of_fate", "nuke", "summon_all", "astral_projection",
            "dimension_door", "mark_recall", "portal_link", "avatar", "blackout", "smite_all", "world_storm", "time_stop");

    static void firework(Location l) {
        l.getWorld().spawn(l, Firework.class, fw -> {
            FireworkMeta m = fw.getFireworkMeta();
            m.addEffect(FireworkEffect.builder().withColor(Fx.rainbow(Fx.rng().nextDouble()), Fx.rainbow(Fx.rng().nextDouble()))
                    .with(FireworkEffect.Type.BALL_LARGE).flicker(true).build());
            m.setPower(0);
            fw.setFireworkMeta(m);
            fw.detonate();
        });
    }

    static void register(PowerRegistry r) {
        var C = Power.Category.CHAOS;

        r.add(Power.active("chaos_bolt", "Chaos Bolt", Material.FIREWORK_STAR, C, 2,
                "A rainbow bolt with a random nasty effect.", p -> Spells.bolt(p, CHAOS, 1.6, 60, 0.6, 8, 0)));

        r.add(Power.active("wild_magic", "Wild Magic", Material.BREWING_STAND, C, 10,
                "Cast a completely random power. Could be anything.", p -> {
                    List<Power> pool = new ArrayList<>();
                    for (Power pw : OmnipotencePlugin.get().registry().all()) {
                        if (pw.isForm() || NO_WILD.contains(pw.id) || OmnipotencePlugin.get().powers().isDisabledInConfig(pw.id)) continue;
                        pool.add(pw);
                    }
                    Power pick = pool.get(Fx.rng().nextInt(pool.size()));
                    Text.title(p, "", "<rainbow>Wild Magic:</rainbow> <white>" + pick.name, 0, 30, 10);
                    try { pick.cast.run(p); } catch (Throwable ignored) { }
                    return true;
                }));

        r.add(Power.active("confetti_cannon", "Confetti Cannon", Material.FIREWORK_ROCKET, C, 6,
                "Blast a cone of exploding confetti that throws enemies around.", p -> {
                    Vector d = Fx.dir(p);
                    for (int i = 1; i <= 6; i++) {
                        final int k = i;
                        Fx.later(k * 2L, () -> {
                            Location l = Fx.eye(p).add(d.clone().multiply(k * 2.5));
                            firework(l);
                            for (LivingEntity e : Spells.enemiesNear(p, l, 3)) { Fx.damage(e, 4, p); e.setVelocity(d.clone().multiply(1.5).setY(0.8)); }
                        });
                    }
                    return true;
                }));

        r.add(Power.active("shuffle", "Shuffle", Material.ENDER_PEARL, C, 15,
                "Everything within 20 blocks swaps places at random.", p -> {
                    List<LivingEntity> list = new ArrayList<>(Fx.nearby(p.getLocation(), 20, p));
                    if (list.size() < 2) return false;
                    List<Location> spots = new ArrayList<>();
                    for (LivingEntity e : list) spots.add(e.getLocation());
                    Collections.shuffle(spots);
                    for (int i = 0; i < list.size(); i++) {
                        Spells.burst(list.get(i).getLocation().add(0, 1, 0), CHAOS, 1);
                        list.get(i).teleport(spots.get(i));
                    }
                    Fx.sound(p.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 2f, 1.5f);
                    return true;
                }));

        r.add(Power.active("topsy_turvy", "Topsy-Turvy", Material.SLIME_BLOCK, C, 12,
                "Enemies near you are flung upward spinning, dizzy and confused.", p -> {
                    List<LivingEntity> list = Spells.enemiesNear(p, p.getLocation(), 15);
                    for (LivingEntity e : list) {
                        e.setVelocity(new Vector(Fx.rng().nextDouble(-1, 1), 1.6, Fx.rng().nextDouble(-1, 1)));
                        Fx.effect(e, PotionEffectType.NAUSEA, 200, 0);
                        Fx.effect(e, PotionEffectType.SLOW_FALLING, 60, 0);
                    }
                    return !list.isEmpty();
                }));

        r.add(Power.active("explosive_sheep", "Explosive Sheep", Material.WHITE_WOOL, C, 15,
                "Six rainbow sheep wander out... and explode three seconds later.", p -> {
                    Location t = Fx.targetLoc(p, 40);
                    DyeColor[] cols = DyeColor.values();
                    for (int i = 0; i < 6; i++) {
                        Sheep s = t.getWorld().spawn(Fx.ground(Fx.randomAround(t, 4)), Sheep.class, sh -> { sh.setColor(cols[Fx.rng().nextInt(cols.length)]); sh.setPersistent(false); });
                        Fx.repeat(60, 1, k -> {
                            if (!s.isValid()) return;
                            if (k % 6 == 0) s.setColor(cols[Fx.rng().nextInt(cols.length)]);
                            if (k == 59) { Location l = s.getLocation(); s.remove(); Fx.explode(l, 3f, false, p); firework(l); }
                        });
                    }
                    Fx.sound(t, Sound.ENTITY_SHEEP_AMBIENT, 2f, 1.5f);
                    return true;
                }));

        r.add(Power.active("rubber_band", "Rubber Band", Material.LEAD, C, 10,
                "Yank a creature back and forth like it's tied to a rubber band.", p -> Spells.curse(p, CHAOS, 50, 2, (e, pl) -> Fx.repeat(6, 8, i -> {
                    if (!e.isValid()) return;
                    Vector to = pl.getLocation().toVector().subtract(e.getLocation().toVector()).normalize();
                    e.setVelocity((i % 2 == 0 ? to : to.multiply(-1)).multiply(2).setY(0.5));
                    if (i == 5) Fx.damage(e, 6, pl);
                }))));

        r.add(Power.active("dice_of_fate", "Dice of Fate", Material.BONE_BLOCK, C, 15,
                "Roll the dice. 1 to 6. Something happens.", p -> {
                    int roll = Fx.rng().nextInt(6) + 1;
                    Text.title(p, "<white><bold>🎲 " + roll, "", 0, 30, 10);
                    Location t = Fx.targetLoc(p, 80);
                    switch (roll) {
                        case 1 -> { p.getWorld().strikeLightningEffect(p.getLocation()); Text.actionBar(p, "<gray>Bad luck... (harmless)"); }
                        case 2 -> { Fx.effect(p, PotionEffectType.REGENERATION, 200, 3); Fx.effect(p, PotionEffectType.ABSORPTION, 600, 3); }
                        case 3 -> DestructionPowers.dropMeteor(p, t.clone().add(0, 50, 0), 6f);
                        case 4 -> { for (int i = 0; i < 4; i++) SummonPowers.minion(Wolf.class, Fx.ground(Fx.randomAround(p.getLocation(), 3)), p, 60, w -> { w.setOwner(p); w.setTamed(true); }); }
                        case 5 -> { for (LivingEntity e : Spells.enemiesNear(p, p.getLocation(), 30)) Fx.effect(e, PotionEffectType.BLINDNESS, 200, 0); }
                        default -> { Fx.explode(t, 8f, false, p); Spells.nova(p, t, CHAOS, 18, 15, 2); }
                    }
                    return true;
                }));

        r.add(Power.active("disco_inferno", "Disco Inferno", Material.JUKEBOX, C, 30,
                "Throw a deadly dance party: flashing lights, fireworks and burning floors for 8 seconds.", p -> {
                    Location c = p.getLocation();
                    Fx.repeat(16, 10, i -> {
                        firework(Fx.randomAround(c, 10).add(0, 2, 0));
                        c.getWorld().spawnParticle(Particle.NOTE, c.clone().add(0, 3, 0), 20, 6, 2, 6, 1);
                        for (LivingEntity e : Spells.enemiesNear(p, c, 12)) Fx.quietEffect(e, PotionEffectType.GLOWING, 20, 0);
                    });
                    Fx.repeat(16, 10, k -> Fx.sound(c, Sound.BLOCK_NOTE_BLOCK_BELL, 2f, 0.5f + (k % 8) * 0.2f));
                    return Spells.zone(p, c, CHAOS, 12, 8, 2, 0);
                }));

        r.add(Power.active("slip", "Banana Peel", Material.YELLOW_DYE, C, 8,
                "Every enemy near you slips and goes flying.", p -> {
                    List<LivingEntity> list = Spells.enemiesNear(p, p.getLocation(), 12);
                    for (LivingEntity e : list) {
                        e.setVelocity(new Vector(Fx.rng().nextDouble(-1.2, 1.2), 0.7, Fx.rng().nextDouble(-1.2, 1.2)));
                        Fx.effect(e, PotionEffectType.SLOWNESS, 60, 3);
                    }
                    Fx.sound(p.getLocation(), Sound.ENTITY_SLIME_SQUISH, 2f, 1.8f);
                    return !list.isEmpty();
                }));

        r.add(Power.active("size_chaos", "Size Chaos", Material.PUFFERFISH, C, 20,
                "Everything near you randomly shrinks or grows for 20 seconds.", p -> {
                    List<LivingEntity> list = Fx.nearby(p.getLocation(), 15, p);
                    for (LivingEntity e : list) {
                        double amt = Fx.rng().nextBoolean() ? -0.6 : 1.5 + Fx.rng().nextDouble();
                        ControlPowers.tempAttr(e, Attribute.SCALE, "omni_sizechaos", amt, 20);
                        Spells.burst(e.getEyeLocation(), CHAOS, 1);
                    }
                    return !list.isEmpty();
                }));

        r.add(Power.active("chaos_rain", "Chaos Rain", Material.MAGENTA_DYE, C, 18,
                "Rainbow chaos falls from the sky, each drop doing something different.", p -> Spells.rain(p, Fx.targetLoc(p, 80), CHAOS, 14, 35, 5)));

        r.add(Power.active("pig_prison", "Pig Prison", Material.PORKCHOP, C, 15,
                "Stick a creature on a pig and send it galloping away.", p -> Spells.curse(p, CHAOS, 40, 2, (e, pl) -> {
                    Pig pig = e.getWorld().spawn(e.getLocation(), Pig.class, pg -> { pg.setPersistent(false); pg.setSaddle(true); });
                    pig.addPassenger(e);
                    Fx.effect(pig, PotionEffectType.SPEED, 200, 4);
                    Fx.repeat(40, 5, i -> { if (pig.isValid()) pig.setVelocity(new Vector(Fx.rng().nextDouble(-1, 1), 0.3, Fx.rng().nextDouble(-1, 1))); });
                    Fx.later(200, () -> { if (pig.isValid()) pig.remove(); });
                })));

        r.add(Power.active("boing", "Boing", Material.SLIME_BALL, C, 15,
                "All enemies near you bounce uncontrollably for 6 seconds.", p -> {
                    List<LivingEntity> list = Spells.enemiesNear(p, p.getLocation(), 15);
                    if (list.isEmpty()) return false;
                    Fx.repeat(60, 2, i -> {
                        for (LivingEntity e : list) if (e.isValid() && e.isOnGround()) {
                            e.setVelocity(e.getVelocity().setY(1.1));
                            e.getWorld().spawnParticle(Particle.ITEM_SLIME, e.getLocation(), 8, 0.3, 0.1, 0.3, 0);
                        }
                    });
                    return true;
                }));

        r.add(Power.active("chaos_nova", "Chaos Nova", Material.MAGENTA_GLAZED_TERRACOTTA, C, 12,
                "A rainbow ring of chaos tears outward from you.", p -> Spells.nova(p, p.getLocation(), CHAOS, 14, 9, 1.4)));

        r.add(Power.active("color_blast", "Prism Blast", Material.PRISMARINE_CRYSTALS, C, 10,
                "A prism splits your blast into seven colored beams.", p -> {
                    for (int i = 0; i < 7; i++) {
                        Vector d = Fx.dir(p).rotateAroundY(Math.toRadians((i - 3) * 8));
                        Color c = Fx.rainbow(i / 7.0);
                        Spells.Theme t = new Spells.Theme(c, c, Particle.END_ROD, Sound.BLOCK_AMETHYST_BLOCK_CHIME, Sound.BLOCK_AMETHYST_BLOCK_HIT, CHAOS.onHit());
                        final Vector dir = d;
                        Fx.later(i, () -> Spells.boltFrom(p, Fx.eye(p).add(dir), dir, t, 2.2, 60, 0.4, 7, 0, 0));
                    }
                    return true;
                }));
    }
}
