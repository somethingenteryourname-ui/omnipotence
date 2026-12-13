package me.omnipotence;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/** Shared helpers for powers: targeting, particles, damage, explosions, scheduling. */
public final class Fx {

    private Fx() {}

    public static OmnipotencePlugin plugin() {
        return OmnipotencePlugin.get();
    }

    public static ThreadLocalRandom rng() {
        return ThreadLocalRandom.current();
    }

    // ---------------- scheduling ----------------

    public static void later(long ticks, Runnable r) {
        Bukkit.getScheduler().runTaskLater(plugin(), r, Math.max(1, ticks));
    }

    /** Runs the consumer `times` times, every `period` ticks, passing the step number (0..times-1). */
    public static void repeat(int times, long period, IntConsumer step) {
        new BukkitRunnable() {
            int i = 0;
            @Override public void run() {
                if (i >= times) { cancel(); return; }
                try { step.accept(i); } catch (Throwable t) { cancel(); plugin().getLogger().warning("Power error: " + t); }
                i++;
            }
        }.runTaskTimer(plugin(), 0L, Math.max(1, period));
    }

    // ---------------- colors / particles ----------------

    public static Color rainbow(double t) {
        float hue = (float) (t - Math.floor(t));
        int rgb = java.awt.Color.HSBtoRGB(hue, 0.85f, 1f) & 0xFFFFFF;
        return Color.fromRGB(rgb);
    }

    public static double now() {
        return (System.currentTimeMillis() % 100000L) / 1000.0;
    }

    public static void dust(Location l, Color c, float size, int count, double spread) {
        l.getWorld().spawnParticle(Particle.DUST, l, count, spread, spread, spread, 0,
                new Particle.DustOptions(c, size));
    }

    public static void particle(Location l, Particle p, int count, double spread, double speed) {
        l.getWorld().spawnParticle(p, l, count, spread, spread, spread, speed);
    }

    public static void blockDust(Location l, Material m, int count, double spread) {
        l.getWorld().spawnParticle(Particle.BLOCK, l, count, spread, spread, spread, 0, m.createBlockData());
    }

    public static void ring(Location center, double radius, Particle p, int points) {
        for (int i = 0; i < points; i++) {
            double a = Math.PI * 2 * i / points;
            Location l = center.clone().add(Math.cos(a) * radius, 0.1, Math.sin(a) * radius);
            l.getWorld().spawnParticle(p, l, 1, 0, 0, 0, 0);
        }
    }

    public static void rainbowRing(Location center, double radius, int points, float size) {
        double t = now();
        for (int i = 0; i < points; i++) {
            double a = Math.PI * 2 * i / points;
            Location l = center.clone().add(Math.cos(a) * radius, 0.1, Math.sin(a) * radius);
            dust(l, rainbow(t + (double) i / points), size, 1, 0);
        }
    }

    public static void sound(Location l, Sound s, float vol, float pitch) {
        l.getWorld().playSound(l, s, vol, pitch);
    }

    // ---------------- targeting ----------------

    public static Location eye(Player p) {
        return p.getEyeLocation();
    }

    public static Vector dir(Player p) {
        return p.getEyeLocation().getDirection().normalize();
    }

    public static Block targetBlock(Player p, int range) {
        return p.getTargetBlockExact(range, FluidCollisionMode.NEVER);
    }

    /** Where the player is looking: the block hit, or the point at max range. */
    public static Location targetLoc(Player p, int range) {
        Block b = targetBlock(p, range);
        if (b != null) return b.getLocation().add(0.5, 1, 0.5);
        return eye(p).add(dir(p).multiply(range));
    }

    /** The surface block under a location (top of the ground). */
    public static Location ground(Location l) {
        World w = l.getWorld();
        Block b = w.getHighestBlockAt(l.getBlockX(), l.getBlockZ());
        return b.getLocation().add(0.5, 1, 0.5);
    }

    public static LivingEntity targetEntity(Player p, int range) {
        RayTraceResult r = p.getWorld().rayTraceEntities(eye(p), dir(p), range, 1.3,
                e -> e instanceof LivingEntity && !e.equals(p) && !(e instanceof ArmorStand));
        if (r == null || !(r.getHitEntity() instanceof LivingEntity le)) return null;
        // make sure there's no wall in the way
        RayTraceResult wall = p.getWorld().rayTraceBlocks(eye(p), dir(p), eye(p).distance(le.getLocation()),
                FluidCollisionMode.NEVER, true);
        if (wall != null && wall.getHitBlock() != null
                && eye(p).distance(wall.getHitPosition().toLocation(p.getWorld())) + 1 < eye(p).distance(le.getEyeLocation())) {
            return null;
        }
        return le;
    }

    public static List<LivingEntity> nearby(Location l, double r, Entity exclude) {
        List<LivingEntity> out = new ArrayList<>();
        for (Entity e : l.getWorld().getNearbyEntities(l, r, r, r)) {
            if (e instanceof LivingEntity le && !e.equals(exclude) && !(e instanceof ArmorStand) && !le.isDead()) {
                if (e instanceof Player pl && (pl.getGameMode() == org.bukkit.GameMode.SPECTATOR)) continue;
                out.add(le);
            }
        }
        return out;
    }

    /** Walks along the player's look direction calling `each` on every point. Stops at solid blocks if stopAtWall. */
    public static Location beam(Player p, double range, double step, boolean stopAtWall, Consumer<Location> each) {
        Location start = eye(p).add(dir(p).multiply(0.8));
        Vector d = dir(p).multiply(step);
        Vector up = Math.abs(d.clone().normalize().getY()) > 0.95 ? new Vector(1, 0, 0) : new Vector(0, 1, 0);
        Vector s1 = d.clone().normalize().crossProduct(up).normalize();
        Vector s2 = d.clone().normalize().crossProduct(s1).normalize();
        Location cur = start.clone();
        double t0 = now();
        int i = 0;
        for (double t = 0; t < range; t += step) {
            cur.add(d);
            if (stopAtWall && cur.getBlock().getType().isSolid()) break;
            each.accept(cur.clone());
            if (dramatic() && i++ % 2 == 0) {
                // a rainbow double helix wrapped around every beam
                double a = t * 1.3;
                for (int k = 0; k < 2; k++) {
                    double aa = a + k * Math.PI;
                    Vector off = s1.clone().multiply(Math.cos(aa) * 0.55).add(s2.clone().multiply(Math.sin(aa) * 0.55));
                    dust(cur.clone().add(off), rainbow(t / 18.0 + t0 + k * 0.5), 1.1f, 1, 0);
                }
            }
        }
        return cur;
    }

    // ---------------- drama ----------------

    public static boolean dramatic() {
        return plugin().getConfig().getBoolean("dramatic-effects", true);
    }

    public static double scale() {
        return Math.max(0.2, plugin().getConfig().getDouble("power-scale", 1.5));
    }

    /** A big colorful blast effect: flash, rainbow shockwave rings, sparks and a deep boom. */
    public static void burst(Location l, float power) {
        if (!dramatic() || l.getWorld() == null) return;
        Location c = l.clone();
        double maxR = Math.min(28, 2 + power * 1.4);
        c.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, c, Math.max(1, (int) (power / 4)), power / 5, power / 6, power / 5, 0);
        c.getWorld().spawnParticle(Particle.END_ROD, c, (int) (20 + power * 8), 0.3, 0.3, 0.3, 0.25 + power * 0.04);
        c.getWorld().spawnParticle(Particle.FLAME, c, (int) (10 + power * 5), power / 4, power / 5, power / 4, 0.08);
        c.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, c, (int) (5 + power * 3), power / 4, power / 5, power / 4, 0.06);
        dust(c, Color.WHITE, 4f, 20, power / 6);
        double t0 = now();
        repeat(10, 1, i -> {
            double r = maxR * (i + 1) / 10.0;
            int pts = (int) Math.max(16, r * 7);
            for (int k = 0; k < pts; k++) {
                double a = Math.PI * 2 * k / pts;
                Location ring = c.clone().add(Math.cos(a) * r, 0.2 + (i % 2) * 0.3, Math.sin(a) * r);
                dust(ring, rainbow(t0 + (double) k / pts + i * 0.05), 2.2f, 1, 0.05);
            }
            if (i < 5) {
                for (int k = 0; k < 10; k++) {
                    Vector v = new Vector(rng().nextGaussian(), rng().nextGaussian() * 0.7 + 0.6, rng().nextGaussian()).normalize().multiply(r * 0.6);
                    dust(c.clone().add(v), rainbow(t0 + k / 10.0), 2.6f, 1, 0.1);
                }
            }
        });
        if (power >= 4) sound(c, Sound.ENTITY_GENERIC_EXPLODE, Math.min(8f, power / 2), 0.5f);
        if (power >= 8) sound(c, Sound.ENTITY_WARDEN_SONIC_BOOM, Math.min(8f, power / 3), 0.5f);
    }

    // ---------------- damage / effects ----------------

    public static void damage(LivingEntity e, double amount, Player source) {
        if (e.isDead()) return;
        e.damage(amount, source);
        if (dramatic()) {
            Location at = e.getLocation().add(0, e.getHeight() * 0.6, 0);
            double t0 = now();
            for (int k = 0; k < 8; k++) dust(at, rainbow(t0 + k / 8.0), 1.6f, 1, 0.35);
            e.getWorld().spawnParticle(Particle.CRIT, at, 8, 0.3, 0.3, 0.3, 0.4);
        }
    }

    public static void effect(LivingEntity e, PotionEffectType type, int ticks, int amp) {
        e.addPotionEffect(new PotionEffect(type, ticks, amp, false, true, true));
    }

    public static void quietEffect(LivingEntity e, PotionEffectType type, int ticks, int amp) {
        e.addPotionEffect(new PotionEffect(type, ticks, amp, true, false, true));
    }

    public static boolean destructionAllowed() {
        return plugin().getConfig().getBoolean("allow-block-destruction", true);
    }

    /** Scales a power's explosion by power-scale, capped at max-explosion-power. */
    public static float clampPower(float power) {
        return (float) Math.min(power * scale(), plugin().getConfig().getDouble("max-explosion-size", 24));
    }

    public static void explode(Location l, float power, boolean fire, Player source) {
        float p = clampPower(power);
        l.getWorld().createExplosion(l, p, fire, destructionAllowed(), source);
        burst(l, p);
    }

    public static void lightning(Location l, Player source) {
        var strike = l.getWorld().strikeLightning(l);
        if (source != null) strike.setCausingPlayer(source);
        if (dramatic()) {
            Location g = l.clone();
            double t0 = now();
            g.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, g.clone().add(0, 1, 0), 60, 0.6, 1.5, 0.6, 0.4);
            for (int y = 0; y < 14; y++) dust(g.clone().add(rng().nextDouble(-0.3, 0.3), y, rng().nextDouble(-0.3, 0.3)), rainbow(t0 + y / 14.0), 2f, 1, 0.05);
            rainbowRing(g, 2.5, 30, 1.8f);
            g.getWorld().spawnParticle(Particle.FLASH, g.clone().add(0, 1, 0), 1, 0, 0, 0, 0, Color.WHITE);
        }
    }

    /** Can a power delete / move this block? */
    public static boolean breakable(Block b) {
        Material m = b.getType();
        if (m.isAir() || m.getHardness() < 0) return false;
        if (m == Material.REINFORCED_DEEPSLATE || m == Material.END_PORTAL_FRAME || m == Material.END_PORTAL
                || m == Material.NETHER_PORTAL || m == Material.END_GATEWAY || m == Material.SPAWNER) return false;
        if (plugin().tempBlocks().isTemp(b)) return false;
        return !(b.getState(false) instanceof org.bukkit.block.Container);
    }

    public static void knock(Entity e, Location from, double strength, double up) {
        Vector v = e.getLocation().toVector().subtract(from.toVector());
        if (v.lengthSquared() < 0.01) v = new Vector(rng().nextDouble() - 0.5, 0, rng().nextDouble() - 0.5);
        v.setY(0).normalize().multiply(strength).setY(up);
        e.setVelocity(v);
    }

    public static void pull(Entity e, Location to, double strength) {
        Vector v = to.toVector().subtract(e.getLocation().toVector());
        if (v.lengthSquared() < 0.01) return;
        e.setVelocity(v.normalize().multiply(strength));
    }

    public static Location randomAround(Location c, double r) {
        double a = rng().nextDouble() * Math.PI * 2;
        double d = Math.sqrt(rng().nextDouble()) * r;
        return c.clone().add(Math.cos(a) * d, 0, Math.sin(a) * d);
    }

    /** Sphere of block positions around a center. */
    public static List<Block> sphere(Location c, int r, boolean hollow) {
        List<Block> out = new ArrayList<>();
        int cx = c.getBlockX(), cy = c.getBlockY(), cz = c.getBlockZ();
        for (int x = -r; x <= r; x++)
            for (int y = -r; y <= r; y++)
                for (int z = -r; z <= r; z++) {
                    double d = x * x + y * y + z * z;
                    if (d > r * r + 0.5) continue;
                    if (hollow && d < (r - 1) * (r - 1)) continue;
                    int by = cy + y;
                    if (by < c.getWorld().getMinHeight() || by >= c.getWorld().getMaxHeight()) continue;
                    out.add(c.getWorld().getBlockAt(cx + x, by, cz + z));
                }
        return out;
    }

    /** Top solid blocks in a circle. */
    public static List<Block> surface(Location c, int r) {
        List<Block> out = new ArrayList<>();
        World w = c.getWorld();
        for (int x = -r; x <= r; x++)
            for (int z = -r; z <= r; z++) {
                if (x * x + z * z > r * r) continue;
                out.add(w.getHighestBlockAt(c.getBlockX() + x, c.getBlockZ() + z));
            }
        return out;
    }

    public static boolean isOmnipotent(Entity e) {
        return e instanceof Player p && plugin().events().isOmnipotent(p);
    }
}
