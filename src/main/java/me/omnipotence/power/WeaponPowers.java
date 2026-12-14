package me.omnipotence.power;

import me.omnipotence.Fx;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static me.omnipotence.power.Spells.EARTH;
import static me.omnipotence.power.Spells.STEEL;

/** A master of every weapon ever made. */
final class WeaponPowers {

    private WeaponPowers() {}

    /** Throw a weapon (ItemDisplay) that spins, pierces enemies and optionally flies back. */
    static void throwWeapon(Player p, Material item, double speed, int outTicks, boolean returns, double dmg, float scale) {
        ItemDisplay d = ArsenalPowers.display(Fx.eye(p), item, scale);
        Vector v = Fx.dir(p).multiply(speed);
        Location[] at = {Fx.eye(p)};
        boolean[] back = {false};
        Set<LivingEntity> hit = new HashSet<>();
        Fx.sound(p.getLocation(), Sound.ITEM_TRIDENT_THROW, 2f, 0.8f);
        Fx.repeat(outTicks * 3, 1, i -> {
            if (!d.isValid()) return;
            if (!back[0]) {
                at[0].add(v);
                if (i >= outTicks || at[0].getBlock().getType().isSolid()) {
                    if (!returns) { Spells.burst(at[0], STEEL, 1.5); d.remove(); return; }
                    back[0] = true;
                    hit.clear();
                }
            } else {
                Vector home = Fx.eye(p).toVector().subtract(at[0].toVector());
                if (home.length() < 1.5 || i == outTicks * 3 - 1) { d.remove(); return; }
                at[0].add(home.normalize().multiply(speed * 1.1));
            }
            d.teleport(at[0]);
            d.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f((float) (i * 0.8), 0, 0, 1),
                    new Vector3f(scale, scale, scale), new AxisAngle4f()));
            Fx.dust(at[0], Color.fromRGB(220, 225, 240), 1f, 2, 0.1);
            for (LivingEntity e : Spells.enemiesNear(p, at[0], 1.6 * scale)) if (hit.add(e)) Spells.hit(e, p, STEEL, dmg);
        });
    }

    /** A sweeping arc in front of the player. */
    static void arc(Player p, double radius, double degrees, double dmg, Color c) {
        Location o = p.getLocation();
        Vector f = o.getDirection().setY(0);
        if (f.lengthSquared() < 0.01) f = new Vector(1, 0, 0);
        f.normalize();
        int steps = (int) (degrees / 8);
        for (int k = -steps; k <= steps; k++) {
            Vector d = f.clone().rotateAroundY(Math.toRadians(k * 8));
            for (double rr = 1.5; rr <= radius; rr += 0.6)
                Fx.dust(o.clone().add(d.clone().multiply(rr)).add(0, 1.1, 0), Spells.mix(c, Color.WHITE, rr / radius), 1.5f, 1, 0);
        }
        o.getWorld().spawnParticle(Particle.SWEEP_ATTACK, o.clone().add(f.clone().multiply(2)).add(0, 1, 0), 6, 1.5, 0.3, 1.5, 0);
        Fx.sound(o, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 2f, 0.6f);
        for (LivingEntity e : Spells.enemiesNear(p, o, radius + 0.5)) {
            Vector to = e.getLocation().toVector().subtract(o.toVector()).setY(0);
            if (to.lengthSquared() < 0.01 || Math.toDegrees(to.normalize().angle(f)) <= degrees) Spells.hit(e, p, STEEL, dmg);
        }
    }

    static void register(PowerRegistry r) {
        var C = Power.Category.WEAPONS;

        r.add(Power.active("blade_storm", "Blade Storm", Material.IRON_SWORD, C, 12,
                "Spin like a tornado of blades for 3 seconds, cutting everything around you.", p -> {
                    Fx.repeat(30, 2, i -> {
                        Location c = p.getLocation().add(0, 1, 0);
                        for (int k = 0; k < 3; k++) {
                            double a = i * 0.9 + k * Math.PI * 2 / 3;
                            for (double rr = 1; rr <= 4; rr += 0.5) Fx.dust(c.clone().add(Math.cos(a) * rr, 0, Math.sin(a) * rr), Color.fromRGB(230, 235, 250), 1.3f, 1, 0);
                        }
                        c.getWorld().spawnParticle(Particle.SWEEP_ATTACK, c, 3, 2, 0.3, 2, 0);
                        if (i % 3 == 0) {
                            Fx.sound(c, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.5f, 1.2f);
                            for (LivingEntity e : Spells.enemiesNear(p, c, 4.5)) Spells.hit(e, p, STEEL, 4);
                        }
                    });
                    return true;
                }));

        r.add(Power.active("spear_throw", "Spear Throw", Material.TRIDENT, C, 4,
                "Hurl a giant spear that pierces through every enemy in a line.", p -> { throwWeapon(p, Material.TRIDENT, 2.2, 25, false, 14, 1.8f); return true; }));

        r.add(Power.active("sword_beam", "Sword Beam", Material.DIAMOND_SWORD, C, 6,
                "Slash the air so hard a crescent of force flies forward.", p -> Spells.wave(p, STEEL, 25, 2, 14, 1)));

        r.add(Power.active("thousand_cuts", "Thousand Cuts", Material.SHEARS, C, 15,
                "Twenty lightning-fast slashes hit your target in two seconds.", p -> Spells.curse(p, STEEL, 30, 0, (e, pl) -> Fx.repeat(20, 2, i -> {
                    if (!e.isValid()) return;
                    e.setNoDamageTicks(0);
                    Fx.damage(e, 2, pl);
                    e.getWorld().spawnParticle(Particle.SWEEP_ATTACK, e.getEyeLocation(), 1, 0.4, 0.4, 0.4, 0);
                    Fx.sound(e.getLocation(), Sound.ENTITY_PLAYER_ATTACK_STRONG, 0.8f, 1.6f);
                }))));

        r.add(Power.active("axe_boomerang", "Axe Boomerang", Material.NETHERITE_AXE, C, 6,
                "Throw a spinning axe that slices everything on the way out and back.", p -> { throwWeapon(p, Material.NETHERITE_AXE, 1.5, 18, true, 10, 1.6f); return true; }));

        r.add(Power.active("ballista", "Ballista Shot", Material.CROSSBOW, C, 10,
                "A huge bolt that hits like a siege weapon.", p -> {
                    Spells.boltFrom(p, Fx.eye(p).add(Fx.dir(p)), Fx.dir(p), STEEL, 3, 90, 0.8, 25, 2f, 0);
                    Fx.sound(p.getLocation(), Sound.ITEM_CROSSBOW_SHOOT, 2f, 0.5f);
                    return true;
                }));

        r.add(Power.active("shield_bash", "Shield Bash", Material.SHIELD, C, 6,
                "Charge forward behind a shield, flattening and stunning everything in your way.", p -> {
                    Set<LivingEntity> hit = new HashSet<>();
                    Vector d = p.getLocation().getDirection().setY(0);
                    if (d.lengthSquared() < 0.01) return false;
                    d.normalize();
                    final Vector dir = d;
                    Fx.repeat(10, 1, i -> {
                        p.setVelocity(dir.clone().multiply(1.6).setY(0.05));
                        for (LivingEntity e : Spells.enemiesNear(p, p.getLocation(), 2.2)) {
                            if (!hit.add(e)) continue;
                            Fx.damage(e, 8, p);
                            e.setVelocity(dir.clone().multiply(2).setY(0.6));
                            Fx.effect(e, PotionEffectType.SLOWNESS, 60, 5);
                            Fx.sound(e.getLocation(), Sound.ITEM_SHIELD_BLOCK, 2f, 0.6f);
                        }
                    });
                    return true;
                }));

        r.add(Power.active("cleave", "Cleave", Material.GOLDEN_AXE, C, 4,
                "A huge cleaving swing that hits everything in front of you.", p -> { arc(p, 7, 70, 16, Color.fromRGB(255, 210, 120)); return true; }));

        r.add(Power.active("dagger_fan", "Dagger Fan", Material.IRON_NUGGET, C, 5,
                "Throw a wide fan of twelve daggers.", p -> Spells.volley(p, STEEL, 12, 0.45, 2, 5, 0)));

        r.add(Power.active("hammer_quake", "Hammer Quake", Material.MACE, C, 10,
                "Slam a giant hammer into the ground and launch everything around you.", p -> {
                    p.getWorld().spawnParticle(Particle.BLOCK, p.getLocation(), 120, 4, 0.2, 4, 0, p.getLocation().subtract(0, 1, 0).getBlock().getBlockData());
                    Fx.sound(p.getLocation(), Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 3f, 0.6f);
                    return Spells.nova(p, p.getLocation(), EARTH, 12, 12, 0.5);
                }));

        r.add(Power.active("blade_dance", "Blade Dance", Material.GOLDEN_SWORD, C, 15,
                "Flash between up to 8 enemies in a heartbeat, cutting each one.", p -> {
                    Set<LivingEntity> done = new HashSet<>();
                    if (ArsenalPowers.nearestEnemy(p.getLocation(), p, 25, done) == null) return false;
                    Fx.repeat(8, 2, i -> {
                        LivingEntity e = ArsenalPowers.nearestEnemy(p.getLocation(), p, 25, done);
                        if (e == null) return;
                        done.add(e);
                        Location to = e.getLocation().add(Fx.rng().nextDouble(-1.2, 1.2), 0, Fx.rng().nextDouble(-1.2, 1.2));
                        to.setDirection(e.getLocation().toVector().subtract(to.toVector()));
                        Spells.puff(p.getLocation().add(0, 1, 0), STEEL, 0.5, 2f, 6, 0.3);
                        p.teleport(to);
                        Spells.hit(e, p, STEEL, 10);
                        e.getWorld().spawnParticle(Particle.SWEEP_ATTACK, e.getEyeLocation(), 2, 0.3, 0.3, 0.3, 0);
                        Fx.sound(to, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.5f, 1.5f);
                    });
                    return true;
                }));

        r.add(Power.active("execution", "Execution", Material.NETHERITE_SWORD, C, 30,
                "Finish a wounded creature: anything under 40% health dies instantly (players take 20 damage).", p -> Spells.curse(p, STEEL, 20, 0, (e, pl) -> {
                    var max = e.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);
                    double m = max == null ? 20 : max.getValue();
                    if (e instanceof Player) Fx.damage(e, 20, pl);
                    else if (e.getHealth() <= m * 0.4) Fx.damage(e, 10000, pl);
                    else Fx.damage(e, 10, pl);
                    e.getWorld().spawnParticle(Particle.SWEEP_ATTACK, e.getEyeLocation(), 4, 0.3, 0.6, 0.3, 0);
                    Fx.sound(e.getLocation(), Sound.ENTITY_PLAYER_ATTACK_CRIT, 2f, 0.5f);
                })));

        r.add(Power.active("lance_charge", "Lance Charge", Material.IRON_HORSE_ARMOR, C, 10,
                "Charge 25 blocks like a knight, carrying enemies on the end of your lance.", p -> {
                    Set<LivingEntity> hit = new HashSet<>();
                    Vector d = p.getLocation().getDirection().setY(0);
                    if (d.lengthSquared() < 0.01) return false;
                    d.normalize();
                    final Vector dir = d;
                    Fx.repeat(14, 1, i -> {
                        p.setVelocity(dir.clone().multiply(1.9).setY(0.02));
                        Spells.puff(p.getLocation().add(dir.clone().multiply(2)).add(0, 1.2, 0), STEEL, 0.3, 1.5f, 4, 0.1);
                        for (LivingEntity e : Spells.enemiesNear(p, p.getLocation().add(dir.clone().multiply(1.5)), 2)) {
                            e.setVelocity(dir.clone().multiply(2.1).setY(0.2));
                            if (hit.add(e)) Fx.damage(e, 12, p);
                        }
                        if (i == 13) for (LivingEntity e : hit) if (e.isValid()) e.setVelocity(dir.clone().multiply(2.5).setY(1));
                    });
                    Fx.sound(p.getLocation(), Sound.ENTITY_HORSE_GALLOP, 2f, 0.8f);
                    return true;
                }));

        r.add(Power.active("crossbow_barrage", "Crossbow Barrage", Material.ARROW, C, 10,
                "Fire twenty real arrows in quick succession wherever you aim.", p -> {
                    Fx.repeat(20, 2, i -> {
                        Vector d = Fx.dir(p).add(new Vector(Fx.rng().nextDouble(-0.04, 0.04), Fx.rng().nextDouble(-0.04, 0.04), Fx.rng().nextDouble(-0.04, 0.04)));
                        Arrow a = p.launchProjectile(Arrow.class, d.multiply(3));
                        a.setDamage(5);
                        a.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
                        a.setCritical(true);
                        Fx.later(100, a::remove);
                        if (i % 2 == 0) Fx.sound(p.getLocation(), Sound.ITEM_CROSSBOW_SHOOT, 1f, 1.4f);
                    });
                    return true;
                }));

        r.add(Power.active("sword_halo", "Sword Halo", Material.STONE_SWORD, C, 12,
                "Eight swords of light circle you, then fly at your enemies.", p -> Spells.orbitals(p, STEEL, 8, 8)));

        r.add(Power.active("whirlwind_slash", "Whirlwind Slash", Material.WIND_CHARGE, C, 6,
                "A full 360° slash that blasts every enemy around you away.", p -> {
                    arc(p, 6, 180, 12, Color.fromRGB(200, 240, 255));
                    for (LivingEntity e : Spells.enemiesNear(p, p.getLocation(), 6.5)) Fx.knock(e, p.getLocation(), 1.6, 0.5);
                    return true;
                }));
    }

    @SuppressWarnings("unused")
    private static List<String> none() { return List.of(); }
}
