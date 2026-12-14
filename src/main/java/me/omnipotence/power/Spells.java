package me.omnipotence.power;

import me.omnipotence.Fx;
import me.omnipotence.OmnipotencePlugin;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;

/**
 * A toolkit of spell shapes (bolt, nova, zone, rain, ray, wave, pillar, orbitals, curse...)
 * that can be cast in any "theme" (fire, frost, void, blood, cosmic...). Each theme has its own
 * colors, particles, sounds and a special effect on whatever it hits.
 */
final class Spells {

    private Spells() {}

    /** Colors + particles + what happens to anything the spell hits. */
    record Theme(Color a, Color b, Particle extra, Sound cast, Sound hit, BiConsumer<LivingEntity, Player> onHit) {}

    static Color mix(Color a, Color b, double f) {
        f = Math.max(0, Math.min(1, f));
        return Color.fromRGB((int) (a.getRed() + (b.getRed() - a.getRed()) * f),
                (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * f),
                (int) (a.getBlue() + (b.getBlue() - a.getBlue()) * f));
    }

    static final Theme FIRE = new Theme(Color.fromRGB(255, 220, 60), Color.fromRGB(255, 60, 10), Particle.FLAME,
            Sound.ENTITY_BLAZE_SHOOT, Sound.ITEM_FIRECHARGE_USE, (e, p) -> e.setFireTicks(120));
    static final Theme FROST = new Theme(Color.fromRGB(220, 250, 255), Color.fromRGB(80, 170, 255), Particle.SNOWFLAKE,
            Sound.BLOCK_GLASS_BREAK, Sound.BLOCK_POWDER_SNOW_BREAK, (e, p) -> { e.setFreezeTicks(Math.min(e.getMaxFreezeTicks() + 80, e.getFreezeTicks() + 140)); Fx.quietEffect(e, PotionEffectType.SLOWNESS, 80, 2); });
    static final Theme VENOM = new Theme(Color.fromRGB(170, 255, 80), Color.fromRGB(40, 120, 30), Particle.ITEM_SLIME,
            Sound.ENTITY_SPIDER_HURT, Sound.ENTITY_SLIME_SQUISH, (e, p) -> { Fx.quietEffect(e, PotionEffectType.POISON, 100, 1); Fx.quietEffect(e, PotionEffectType.HUNGER, 100, 1); });
    static final Theme VOID = new Theme(Color.fromRGB(190, 90, 255), Color.fromRGB(30, 0, 60), Particle.REVERSE_PORTAL,
            Sound.ENTITY_ENDERMAN_TELEPORT, Sound.BLOCK_PORTAL_TRIGGER, (e, p) -> { Fx.quietEffect(e, PotionEffectType.LEVITATION, 30, 1); Fx.quietEffect(e, PotionEffectType.WEAKNESS, 80, 1); });
    static final Theme BLOOD = new Theme(Color.fromRGB(255, 40, 60), Color.fromRGB(90, 0, 10), Particle.DAMAGE_INDICATOR,
            Sound.ENTITY_PLAYER_HURT_SWEET_BERRY_BUSH, Sound.ENTITY_PLAYER_HURT, (e, p) -> {
                if (!OmnipotencePlugin.get().powers().isWounded(p)) {
                    var max = p.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);
                    p.setHealth(Math.min(max == null ? 20 : max.getValue(), p.getHealth() + 2));
                }
                Fx.quietEffect(e, PotionEffectType.WITHER, 60, 0);
            });
    static final Theme SOUL = new Theme(Color.fromRGB(110, 240, 255), Color.fromRGB(20, 60, 80), Particle.SOUL,
            Sound.PARTICLE_SOUL_ESCAPE, Sound.ENTITY_VEX_CHARGE, (e, p) -> { Fx.quietEffect(e, PotionEffectType.WITHER, 80, 1); Fx.quietEffect(e, PotionEffectType.SLOWNESS, 60, 1); });
    static final Theme NATURE = new Theme(Color.fromRGB(150, 255, 110), Color.fromRGB(30, 140, 50), Particle.HAPPY_VILLAGER,
            Sound.BLOCK_GRASS_BREAK, Sound.BLOCK_AZALEA_LEAVES_BREAK, (e, p) -> { Fx.quietEffect(e, PotionEffectType.SLOWNESS, 80, 3); Fx.quietEffect(e, PotionEffectType.POISON, 40, 0); });
    static final Theme SHADOW = new Theme(Color.fromRGB(110, 90, 140), Color.fromRGB(10, 5, 20), Particle.SQUID_INK,
            Sound.ENTITY_WARDEN_NEARBY_CLOSE, Sound.ENTITY_PHANTOM_BITE, (e, p) -> { Fx.quietEffect(e, PotionEffectType.DARKNESS, 80, 0); Fx.quietEffect(e, PotionEffectType.BLINDNESS, 30, 0); });
    static final Theme LIGHT = new Theme(Color.fromRGB(255, 255, 230), Color.fromRGB(255, 210, 80), Particle.END_ROD,
            Sound.BLOCK_BEACON_POWER_SELECT, Sound.BLOCK_AMETHYST_BLOCK_CHIME, (e, p) -> { Fx.quietEffect(e, PotionEffectType.GLOWING, 120, 0); e.setFireTicks(40); });
    static final Theme COSMIC = new Theme(Color.fromRGB(140, 180, 255), Color.fromRGB(255, 120, 230), Particle.END_ROD,
            Sound.BLOCK_BEACON_ACTIVATE, Sound.ENTITY_SHULKER_BULLET_HIT, (e, p) -> { e.setVelocity(e.getVelocity().add(new Vector(0, 0.8, 0))); Fx.quietEffect(e, PotionEffectType.GLOWING, 100, 0); });
    static final Theme ARCANE = new Theme(Color.fromRGB(230, 140, 255), Color.fromRGB(80, 60, 255), Particle.ENCHANT,
            Sound.ENTITY_EVOKER_CAST_SPELL, Sound.ENTITY_ILLUSIONER_CAST_SPELL, (e, p) -> { Fx.quietEffect(e, PotionEffectType.WEAKNESS, 100, 1); Fx.quietEffect(e, PotionEffectType.SLOWNESS, 40, 0); });
    static final Theme STORM = new Theme(Color.fromRGB(240, 250, 255), Color.fromRGB(120, 160, 255), Particle.ELECTRIC_SPARK,
            Sound.ITEM_TRIDENT_THUNDER, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, (e, p) -> { e.getWorld().strikeLightningEffect(e.getLocation()); Fx.damage(e, 3, p); });
    static final Theme WIND = new Theme(Color.fromRGB(230, 255, 250), Color.fromRGB(150, 220, 210), Particle.CLOUD,
            Sound.ENTITY_BREEZE_WIND_BURST, Sound.ENTITY_WIND_CHARGE_WIND_BURST, (e, p) -> Fx.knock(e, p.getLocation(), 1.6, 0.7));
    static final Theme STEEL = new Theme(Color.fromRGB(230, 235, 245), Color.fromRGB(120, 130, 150), Particle.CRIT,
            Sound.ENTITY_PLAYER_ATTACK_SWEEP, Sound.ITEM_SHIELD_BREAK, (e, p) -> Fx.quietEffect(e, PotionEffectType.WEAKNESS, 60, 0));
    static final Theme CHAOS = new Theme(Color.fromRGB(255, 80, 200), Color.fromRGB(80, 255, 200), Particle.WITCH,
            Sound.ENTITY_EVOKER_PREPARE_WOLOLO, Sound.ENTITY_FIREWORK_ROCKET_TWINKLE, (e, p) -> {
                switch (Fx.rng().nextInt(5)) {
                    case 0 -> e.setFireTicks(80);
                    case 1 -> Fx.quietEffect(e, PotionEffectType.LEVITATION, 40, 2);
                    case 2 -> Fx.quietEffect(e, PotionEffectType.NAUSEA, 120, 0);
                    case 3 -> e.setVelocity(new Vector(Fx.rng().nextDouble(-1.5, 1.5), 1, Fx.rng().nextDouble(-1.5, 1.5)));
                    default -> e.getWorld().strikeLightningEffect(e.getLocation());
                }
            });
    static final Theme EARTH = new Theme(Color.fromRGB(170, 130, 90), Color.fromRGB(80, 60, 40), Particle.CLOUD,
            Sound.BLOCK_STONE_BREAK, Sound.BLOCK_ANVIL_LAND, (e, p) -> e.setVelocity(new Vector(0, 0.9, 0)));

    static boolean enemy(LivingEntity e, Player p) {
        return ArsenalPowers.enemy(e, p);
    }

    static void puff(Location l, Theme t, double f, float size, int count, double spread) {
        Fx.dust(l, mix(t.a(), t.b(), f), size, count, spread);
    }

    static void hit(LivingEntity e, Player p, Theme t, double dmg) {
        if (!enemy(e, p)) return;
        Fx.damage(e, dmg, p);
        t.onHit().accept(e, p);
    }

    // =================================================================
    //  SHAPES
    // =================================================================

    /** A glowing projectile that flies until it hits something. */
    static boolean bolt(Player p, Theme t, double speed, int range, double size, double dmg, float boom) {
        return boltFrom(p, Fx.eye(p).add(Fx.dir(p)), Fx.dir(p), t, speed, range, size, dmg, boom, 0);
    }

    static boolean boltFrom(Player p, Location from, Vector dir, Theme t, double speed, int range, double size, double dmg, float boom, double homing) {
        Location at = from.clone();
        Vector v = dir.clone().normalize().multiply(speed);
        boolean[] done = {false};
        int ticks = (int) Math.ceil(range / speed);
        Fx.sound(from, t.cast(), 1.5f, 1f);
        Fx.repeat(ticks, 1, i -> {
            if (done[0]) return;
            for (int s = 0; s < 3; s++) {
                at.add(v.clone().multiply(1 / 3.0));
                puff(at, t, Fx.rng().nextDouble(), (float) (1.2 + size), (int) (2 + size * 3), size * 0.3);
                if (at.getBlock().getType().isSolid()) { done[0] = true; break; }
            }
            at.getWorld().spawnParticle(t.extra(), at, 2, size * 0.2, size * 0.2, size * 0.2, 0.01);
            if (homing > 0) {
                LivingEntity tgt = ArsenalPowers.nearestEnemy(at, p, 25, null);
                if (tgt != null) {
                    Vector want = tgt.getEyeLocation().toVector().subtract(at.toVector()).normalize().multiply(speed);
                    v.multiply(1 - homing).add(want.multiply(homing));
                }
            }
            if (!Fx.nearby(at, 1 + size, p).stream().filter(e -> enemy(e, p)).toList().isEmpty()) done[0] = true;
            if (done[0] || i == ticks - 1) {
                done[0] = true;
                burst(at, t, 1.5 + size * 1.5);
                Fx.sound(at, t.hit(), 1.5f, 1f);
                for (LivingEntity e : Fx.nearby(at, 1.5 + size * 1.5, p)) hit(e, p, t, dmg);
                if (boom > 0) Fx.explode(at, boom, false, p);
            }
        });
        return true;
    }

    /** Several bolts at once in a fan. */
    static boolean volley(Player p, Theme t, int count, double spread, double speed, double dmg, double homing) {
        for (int i = 0; i < count; i++) {
            Vector d = Fx.dir(p).add(new Vector(Fx.rng().nextDouble(-spread, spread), Fx.rng().nextDouble(-spread / 2, spread / 2), Fx.rng().nextDouble(-spread, spread)));
            final Vector dir = d;
            Fx.later(1 + i * 2L, () -> boltFrom(p, Fx.eye(p).add(dir), dir, t, speed, 60, 0.4, dmg, 0, homing));
        }
        return true;
    }

    /** A colored explosion of particles (no block damage). */
    static void burst(Location c, Theme t, double radius) {
        for (int k = 0; k < 40; k++) {
            Vector v = new Vector(Fx.rng().nextGaussian(), Fx.rng().nextGaussian(), Fx.rng().nextGaussian()).normalize().multiply(Fx.rng().nextDouble() * radius);
            puff(c.clone().add(v), t, Fx.rng().nextDouble(), 2f, 1, 0);
        }
        c.getWorld().spawnParticle(t.extra(), c, 20, radius / 3, radius / 3, radius / 3, 0.05);
    }

    /** An expanding ring from a point that hits everything once. */
    static boolean nova(Player p, Location c, Theme t, double radius, double dmg, double knock) {
        Set<LivingEntity> done = new HashSet<>();
        Fx.sound(c, t.cast(), 2.5f, 0.7f);
        int steps = (int) Math.max(6, radius);
        Fx.repeat(steps, 1, i -> {
            double r = radius * (i + 1) / steps;
            int pts = (int) Math.max(16, r * 8);
            for (int k = 0; k < pts; k++) {
                double a = Math.PI * 2 * k / pts;
                Location l = c.clone().add(Math.cos(a) * r, 0.3 + Math.sin(a * 3 + i) * 0.2, Math.sin(a) * r);
                puff(l, t, (double) k / pts, 1.8f, 1, 0.05);
            }
            c.getWorld().spawnParticle(t.extra(), c, 6, r / 2, 0.3, r / 2, 0.02);
            for (LivingEntity e : Fx.nearby(c, r + 1, p)) {
                if (e.getLocation().distance(c) < r - 2 || !done.add(e)) continue;
                hit(e, p, t, dmg);
                if (knock != 0 && enemy(e, p)) Fx.knock(e, c, knock, Math.abs(knock) * 0.4);
            }
        });
        return true;
    }

    /** A lingering field that hurts (or pulls) everything inside it. */
    static boolean zone(Player p, Location c, Theme t, double radius, int seconds, double dmgPerSecond, double pull) {
        Fx.sound(c, t.cast(), 2f, 0.6f);
        Fx.repeat(seconds * 10, 2, i -> {
            double spin = i * 0.15;
            for (int k = 0; k < 3; k++) {
                double a = spin + k * Math.PI * 2 / 3;
                for (double r = 1; r <= radius; r += 1.5) {
                    Location l = c.clone().add(Math.cos(a + r * 0.3) * r, 0.2, Math.sin(a + r * 0.3) * r);
                    puff(l, t, r / radius, 1.5f, 1, 0.1);
                }
            }
            if (i % 2 == 0) c.getWorld().spawnParticle(t.extra(), c.clone().add(0, 1, 0), 10, radius / 2, 1, radius / 2, 0.02);
            if (i % 5 == 0) Fx.ring(c, radius, Particle.END_ROD, (int) (radius * 5));
            for (LivingEntity e : Fx.nearby(c, radius, p)) {
                if (!enemy(e, p)) continue;
                if (pull != 0) Fx.pull(e, c, pull);
                if (i % 10 == 0) hit(e, p, t, dmgPerSecond);
            }
        });
        return true;
    }

    /** Projectiles of light/ice/fire rain down over an area. */
    static boolean rain(Player p, Location c, Theme t, double radius, int drops, double dmg) {
        Fx.repeat(drops, 2, i -> {
            Location hitAt = Fx.ground(Fx.randomAround(c, radius));
            Location sky = hitAt.clone().add(Fx.rng().nextDouble(-4, 4), 22, Fx.rng().nextDouble(-4, 4));
            Vector step = hitAt.toVector().subtract(sky.toVector()).multiply(1 / 8.0);
            Fx.repeat(8, 1, k -> {
                Location l = sky.clone().add(step.clone().multiply(k));
                puff(l, t, k / 8.0, 2.2f, 3, 0.15);
                if (k == 7) {
                    burst(hitAt, t, 2);
                    Fx.sound(hitAt, t.hit(), 1f, 1.2f);
                    for (LivingEntity e : Fx.nearby(hitAt, 2.5, p)) hit(e, p, t, dmg);
                }
            });
        });
        return true;
    }

    /** An instant beam. */
    static boolean ray(Player p, Theme t, int range, double width, double dmg) {
        Set<LivingEntity> done = new HashSet<>();
        Fx.sound(p.getLocation(), t.cast(), 2f, 1.4f);
        Fx.beam(p, range, 0.4, true, l -> {
            puff(l, t, Fx.rng().nextDouble(), (float) (1 + width), 2, width * 0.25);
            if (Fx.rng().nextInt(4) == 0) l.getWorld().spawnParticle(t.extra(), l, 1, 0.1, 0.1, 0.1, 0);
            for (LivingEntity e : Fx.nearby(l, width, p)) if (done.add(e)) hit(e, p, t, dmg);
        });
        return true;
    }

    /** A wall of energy rolling forward along the ground. */
    static boolean wave(Player p, Theme t, int length, int halfWidth, double dmg, double push) {
        Vector d = p.getLocation().getDirection().setY(0);
        if (d.lengthSquared() < 0.01) return false;
        d.normalize();
        Vector side = new Vector(-d.getZ(), 0, d.getX());
        Location start = p.getLocation();
        Set<LivingEntity> done = new HashSet<>();
        Fx.sound(start, t.cast(), 2.5f, 0.6f);
        Fx.repeat(length, 1, i -> {
            Location front = start.clone().add(d.clone().multiply(2 + i));
            for (int w = -halfWidth; w <= halfWidth; w++) {
                Location col = front.clone().add(side.clone().multiply(w));
                for (int h = 0; h < 3; h++) puff(col.clone().add(0, h * 0.8, 0), t, (double) h / 3, 1.8f, 1, 0.1);
            }
            for (LivingEntity e : Fx.nearby(front, halfWidth + 1, p)) {
                if (!done.add(e)) continue;
                hit(e, p, t, dmg);
                if (enemy(e, p)) e.setVelocity(d.clone().multiply(push).setY(0.4));
            }
        });
        return true;
    }

    /** A column of energy from the sky. */
    static boolean pillar(Player p, Location c, Theme t, int seconds, double radius, double dmgPer) {
        Fx.sound(c, t.cast(), 3f, 0.5f);
        Fx.repeat(seconds * 10, 2, i -> {
            for (int y = 0; y < 40; y += 2) {
                double a = i * 0.4 + y * 0.3;
                puff(c.clone().add(Math.cos(a) * radius * 0.6, y, Math.sin(a) * radius * 0.6), t, y / 40.0, 2.5f, 2, 0.3);
            }
            c.getWorld().spawnParticle(t.extra(), c, 8, radius / 2, 0.3, radius / 2, 0.05);
            if (i % 5 == 0) for (LivingEntity e : Fx.nearby(c, radius, p)) hit(e, p, t, dmgPer);
        });
        return true;
    }

    /** Orbs circle the caster, then each one fires at the nearest enemy. */
    static boolean orbitals(Player p, Theme t, int count, double dmg) {
        Fx.sound(p.getLocation(), t.cast(), 2f, 1.2f);
        Fx.repeat(40, 1, i -> {
            for (int k = 0; k < count; k++) {
                double a = i * 0.25 + k * Math.PI * 2 / count;
                Location l = p.getLocation().add(Math.cos(a) * 2, 1.5 + Math.sin(i * 0.2 + k) * 0.3, Math.sin(a) * 2);
                puff(l, t, (double) k / count, 2f, 3, 0.1);
            }
            if (i == 39) {
                for (int k = 0; k < count; k++) {
                    double a = i * 0.25 + k * Math.PI * 2 / count;
                    Location from = p.getLocation().add(Math.cos(a) * 2, 1.5, Math.sin(a) * 2);
                    LivingEntity target = ArsenalPowers.nearestEnemy(from, p, 30, null);
                    Vector dir = target != null ? target.getEyeLocation().toVector().subtract(from.toVector()) : Fx.dir(p);
                    final Vector fd = dir;
                    Fx.later(k * 2L + 1, () -> boltFrom(p, from, fd, t, 1.4, 35, 0.3, dmg, 0, 0.25));
                }
            }
        });
        return true;
    }

    /** Hits the target creature you are looking at. */
    static boolean curse(Player p, Theme t, int range, double dmg, BiConsumer<LivingEntity, Player> extra) {
        LivingEntity e = Fx.targetEntity(p, range);
        if (e == null) return false;
        Location a = Fx.eye(p);
        Vector step = e.getEyeLocation().toVector().subtract(a.toVector()).multiply(1 / 24.0);
        for (int k = 0; k < 24; k++) puff(a.add(step), t, k / 24.0, 1.2f, 1, 0.05);
        burst(e.getEyeLocation(), t, 1.5);
        Fx.sound(e.getLocation(), t.hit(), 1.5f, 1f);
        hit(e, p, t, dmg);
        if (extra != null) extra.accept(e, p);
        return true;
    }

    /** Everything within range of the caster. */
    static List<LivingEntity> enemiesNear(Player p, Location c, double r) {
        return Fx.nearby(c, r, p).stream().filter(e -> enemy(e, p)).toList();
    }

    /** A spiralling magic circle on the ground (pure visuals). */
    static void circle(Location c, Theme t, double radius, int ticks) {
        Fx.repeat(ticks / 2, 2, i -> {
            int pts = (int) (radius * 10);
            for (int k = 0; k < pts; k++) {
                double a = Math.PI * 2 * k / pts + i * 0.1;
                puff(c.clone().add(Math.cos(a) * radius, 0.1, Math.sin(a) * radius), t, (double) k / pts, 1.2f, 1, 0);
            }
            for (int k = 0; k < 5; k++) {
                double a1 = i * 0.1 + k * Math.PI * 2 / 5, a2 = a1 + Math.PI * 4 / 5;
                Location p1 = c.clone().add(Math.cos(a1) * radius, 0.1, Math.sin(a1) * radius);
                Location p2 = c.clone().add(Math.cos(a2) * radius, 0.1, Math.sin(a2) * radius);
                Vector st = p2.toVector().subtract(p1.toVector()).multiply(1 / 10.0);
                for (int s = 0; s < 10; s++) puff(p1.add(st), t, s / 10.0, 1f, 1, 0);
            }
        });
    }
}
