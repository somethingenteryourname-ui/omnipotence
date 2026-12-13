package me.omnipotence.power;

import me.omnipotence.Fx;
import me.omnipotence.Keys;
import me.omnipotence.OmnipotencePlugin;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Holding and throwing chunks of the earth and creatures with the mind. */
public final class Telekinesis {

    private static final class Held {
        final List<FallingBlock> blocks = new ArrayList<>();
        final List<Vector> offsets = new ArrayList<>();
        final List<Location> origins = new ArrayList<>();
        LivingEntity entity;
        Location entityOrigin;
        double distance;
        int age;
    }

    private final OmnipotencePlugin plugin;
    private final Map<UUID, Held> held = new HashMap<>();

    public Telekinesis(OmnipotencePlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
    }

    public boolean isHolding(Player p) {
        return held.containsKey(p.getUniqueId());
    }

    private Location holdPoint(Player p, double distance) {
        return Fx.eye(p).add(Fx.dir(p).multiply(distance));
    }

    private void tick() {
        for (UUID id : new ArrayList<>(held.keySet())) {
            Held h = held.get(id);
            Player p = Bukkit.getPlayer(id);
            if (p == null || !p.isOnline() || p.isDead()) { release(id, false); continue; }
            h.age++;
            if (h.age > 20 * 20) { release(id, false); continue; }
            Location center = holdPoint(p, h.distance);
            double lift = Math.min(1.0, h.age / 20.0);
            double ease = lift * lift * (3 - 2 * lift);
            for (int i = 0; i < h.blocks.size(); i++) {
                FallingBlock fb = h.blocks.get(i);
                if (!fb.isValid()) continue;
                Location target = center.clone().add(h.offsets.get(i));
                Location origin = h.origins.get(i);
                Location pos = origin.clone().add(target.toVector().subtract(origin.toVector()).multiply(ease));
                pos.setWorld(center.getWorld());
                fb.teleport(pos);
                fb.setVelocity(new Vector(0, 0, 0));
                fb.setTicksLived(1);
            }
            if (h.entity != null) {
                if (!h.entity.isValid() || h.entity.isDead()) { held.remove(id); continue; }
                Location from = h.entityOrigin;
                Location pos = from.clone().add(center.toVector().subtract(from.toVector()).multiply(ease));
                pos.setDirection(h.entity.getLocation().getDirection());
                h.entity.teleport(pos);
                h.entity.setVelocity(new Vector(0, 0, 0));
                h.entity.setFallDistance(0);
            }
            if (h.age % 2 == 0) {
                center.getWorld().spawnParticle(Particle.REVERSE_PORTAL, center, 12, 1, 1, 1, 0.05);
                Fx.dust(Fx.eye(p).add(Fx.dir(p).multiply(1.2)), Fx.rainbow(h.age / 30.0), 1f, 2, 0.1);
            }
        }
    }

    /** Rips a sphere of earth out of the ground and holds it. */
    public boolean grabEarth(Player p, Block centerBlock, int radius, int cap) {
        if (isHolding(p)) return false;
        Location c = centerBlock.getLocation().add(0.5, 0.5, 0.5);
        List<Block> list = new ArrayList<>();
        for (Block b : Fx.sphere(c, radius, false)) {
            if (!Fx.breakable(b) || b.isLiquid() || !b.getType().isSolid()) continue;
            list.add(b);
        }
        if (list.isEmpty()) return false;
        list.sort(Comparator.comparingDouble(b -> b.getLocation().distanceSquared(c)));
        if (list.size() > cap) list = list.subList(0, cap);

        Held h = new Held();
        h.distance = radius + 7;
        for (Block b : list) {
            BlockData data = b.getBlockData().clone();
            Location at = b.getLocation().add(0.5, 0, 0.5);
            b.setType(Material.AIR, false);
            FallingBlock fb = b.getWorld().spawnFallingBlock(at, data);
            fb.setGravity(false);
            fb.setDropItem(false);
            fb.setHurtEntities(true);
            h.blocks.add(fb);
            h.origins.add(at);
            h.offsets.add(at.toVector().subtract(c.toVector()));
        }
        held.put(p.getUniqueId(), h);
        Fx.sound(c, Sound.BLOCK_RESPAWN_ANCHOR_DEPLETE, 3f, 0.5f);
        Fx.sound(c, Sound.ENTITY_ENDER_DRAGON_FLAP, 3f, 0.5f);
        c.getWorld().spawnParticle(Particle.BLOCK, c, 200, radius, radius, radius, 0, list.get(0).getBlockData());
        return true;
    }

    /** Grabs a creature (or player) and holds it in the air. */
    public boolean grabEntity(Player p, LivingEntity e) {
        if (isHolding(p) || e == null) return false;
        Held h = new Held();
        h.entity = e;
        h.entityOrigin = e.getLocation();
        h.distance = 6 + e.getWidth() * 2;
        held.put(p.getUniqueId(), h);
        Fx.sound(e.getLocation(), Sound.ENTITY_ILLUSIONER_PREPARE_MIRROR, 2f, 0.8f);
        return true;
    }

    /** Throws whatever is held in the direction the player looks. */
    public void throwHeld(Player p) {
        Held h = held.remove(p.getUniqueId());
        if (h == null) return;
        Vector d = Fx.dir(p);
        Fx.sound(p.getLocation(), Sound.ENTITY_WITHER_SHOOT, 2f, 0.6f);
        int i = 0;
        for (FallingBlock fb : h.blocks) {
            if (!fb.isValid()) continue;
            fb.setGravity(true);
            Vector v = d.clone().multiply(2.4).add(new Vector(Fx.rng().nextDouble(-0.08, 0.08),
                    Fx.rng().nextDouble(-0.05, 0.1), Fx.rng().nextDouble(-0.08, 0.08)));
            fb.setVelocity(v);
            Keys.tag(fb, plugin.keys().thrown, p.getUniqueId().toString());
            if (i++ % 8 == 0) Keys.tag(fb, plugin.keys().boom, p.getUniqueId().toString());
        }
        if (h.entity != null && h.entity.isValid()) {
            LivingEntity e = h.entity;
            e.setVelocity(d.clone().multiply(4));
            final boolean[] landed = {false};
            Fx.repeat(60, 1, k -> {
                if (!e.isValid() || landed[0]) return;
                e.getWorld().spawnParticle(Particle.CLOUD, e.getLocation(), 2, 0.2, 0.2, 0.2, 0);
                if (k > 3 && (e.isOnGround() || e.getVelocity().lengthSquared() < 0.05)) {
                    Fx.damage(e, 16, p);
                    e.getWorld().spawnParticle(Particle.EXPLOSION, e.getLocation(), 3, 0.5, 0.5, 0.5, 0);
                    Fx.sound(e.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 1.5f, 1.2f);
                    landed[0] = true;
                }
            });
        }
    }

    private void release(UUID id, boolean keepVelocity) {
        Held h = held.remove(id);
        if (h == null) return;
        for (FallingBlock fb : h.blocks) if (fb.isValid()) { fb.setGravity(true); if (!keepVelocity) fb.setVelocity(new Vector(0, -0.2, 0)); }
    }

    public void drop(Player p) {
        release(p.getUniqueId(), false);
    }

    public void dropAll() {
        for (UUID id : new ArrayList<>(held.keySet())) release(id, false);
    }
}
