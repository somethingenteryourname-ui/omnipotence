package me.omnipotence.power;

import me.omnipotence.Fx;
import me.omnipotence.Keys;
import me.omnipotence.OmnipotencePlugin;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;

import static me.omnipotence.power.Power.Category.TELEKINESIS;

final class TelekinesisPowers {

    private TelekinesisPowers() {}

    private static Telekinesis tk() {
        return OmnipotencePlugin.get().telekinesis();
    }

    /** Shared logic: if already holding something, throw it; otherwise grab. */
    private static boolean grabOrThrow(Player p, java.util.function.Predicate<Player> grab) {
        if (tk().isHolding(p)) {
            tk().throwHeld(p);
            return true;
        }
        boolean ok = grab.test(p);
        if (ok) PowerManager.noCooldown();
        return ok;
    }

    static void register(PowerRegistry r) {

        r.add(Power.active("earth_rip", "Earth Rip", Material.GRASS_BLOCK, TELEKINESIS, 6,
                "Tear a chunk of the earth out with your mind. Cast again to throw it.", p ->
                grabOrThrow(p, pl -> {
                    Block b = Fx.targetBlock(pl, 80);
                    return b != null && Fx.destructionAllowed() && tk().grabEarth(pl, b, 4, 320);
                })));

        r.add(Power.active("mega_earth_rip", "Continental Rip", Material.MOSSY_COBBLESTONE, TELEKINESIS, 30,
                "Rip out a MASSIVE piece of land. Cast again to hurl it.", p ->
                grabOrThrow(p, pl -> {
                    Block b = Fx.targetBlock(pl, 100);
                    return b != null && Fx.destructionAllowed() && tk().grabEarth(pl, b, 7, 900);
                })));

        r.add(Power.active("telekinetic_grab", "Telekinetic Grab", Material.ENDER_PEARL, TELEKINESIS, 3,
                "Lift any creature or player with your mind. Cast again to throw them.", p ->
                grabOrThrow(p, pl -> tk().grabEntity(pl, Fx.targetEntity(pl, 60)))));

        r.add(Power.active("mass_levitate", "Mass Levitation", Material.SHULKER_SHELL, TELEKINESIS, 12,
                "Everything around you floats into the sky.", p -> {
                    for (LivingEntity e : Fx.nearby(p.getLocation(), 22, p)) Fx.effect(e, PotionEffectType.LEVITATION, 100, 2);
                    Fx.sound(p.getLocation(), Sound.ENTITY_SHULKER_SHOOT, 2f, 0.5f);
                    p.getWorld().spawnParticle(Particle.END_ROD, p.getLocation(), 120, 10, 2, 10, 0.05);
                    return true;
                }));

        r.add(Power.active("gravity_slam", "Gravity Slam", Material.ANVIL, TELEKINESIS, 12,
                "Lift everyone up... then slam them into the ground.", p -> {
                    List<LivingEntity> list = Fx.nearby(p.getLocation(), 18, p);
                    if (list.isEmpty()) return false;
                    for (LivingEntity e : list) e.setVelocity(new Vector(0, 2.2, 0));
                    Fx.sound(p.getLocation(), Sound.ENTITY_EVOKER_CAST_SPELL, 2f, 0.6f);
                    Fx.later(22, () -> {
                        for (LivingEntity e : list) {
                            if (!e.isValid()) continue;
                            e.setVelocity(new Vector(0, -5, 0));
                            Fx.later(6, () -> {
                                if (!e.isValid()) return;
                                Fx.damage(e, 12, p);
                                e.getWorld().spawnParticle(Particle.EXPLOSION, e.getLocation(), 2, 0.3, 0.1, 0.3, 0);
                            });
                        }
                        Fx.sound(p.getLocation(), Sound.BLOCK_ANVIL_LAND, 2f, 0.5f);
                    });
                    return true;
                }));

        r.add(Power.active("black_hole", "Black Hole", Material.OBSIDIAN, TELEKINESIS, 40,
                "Open a singularity that swallows creatures and the land itself.", p -> {
                    Location c = Fx.targetLoc(p, 80).add(0, 6, 0);
                    List<FallingBlock> sucked = new ArrayList<>();
                    Fx.sound(c, Sound.BLOCK_END_PORTAL_SPAWN, 4f, 0.5f);
                    Fx.repeat(140, 1, i -> {
                        c.getWorld().spawnParticle(Particle.SQUID_INK, c, 25, 0.8, 0.8, 0.8, 0.01);
                        c.getWorld().spawnParticle(Particle.REVERSE_PORTAL, c, 30, 4, 4, 4, 0.2);
                        Fx.rainbowRing(c, 4 + Math.sin(i / 5.0), 36, 2f);
                        Fx.rainbowRing(c, 9 + Math.sin(i / 7.0) * 2, 60, 1.4f);
                        for (Entity e : c.getWorld().getNearbyEntities(c, 40, 40, 40)) {
                            if (e.equals(p) || e instanceof FallingBlock) continue;
                            double d = e.getLocation().distance(c);
                            Fx.pull(e, c, Math.min(1.2, 0.25 + 6 / Math.max(d, 1)));
                            if (d < 3 && e instanceof LivingEntity le && i % 10 == 0) Fx.damage(le, 5, p);
                        }
                        if (i % 3 == 0 && Fx.destructionAllowed()) {
                            Block top = c.getWorld().getHighestBlockAt(Fx.randomAround(c, 22));
                            if (Fx.breakable(top) && top.getLocation().distance(c) < 40) {
                                Material m = top.getType();
                                top.setType(Material.AIR, false);
                                FallingBlock fb = c.getWorld().spawnFallingBlock(top.getLocation().add(0.5, 0.5, 0.5), m.createBlockData());
                                fb.setDropItem(false);
                                fb.setGravity(false);
                                sucked.add(fb);
                            }
                        }
                        for (FallingBlock fb : sucked) {
                            if (!fb.isValid()) continue;
                            if (fb.getLocation().distance(c) < 1.5) { fb.remove(); continue; }
                            Fx.pull(fb, c, 0.7);
                            fb.setTicksLived(1);
                        }
                        if (i % 20 == 0) Fx.sound(c, Sound.BLOCK_PORTAL_AMBIENT, 3f, 0.5f);
                        if (i == 139) {
                            for (FallingBlock fb : sucked) if (fb.isValid()) fb.remove();
                            Fx.explode(c, 12f, false, p);
                            c.getWorld().spawnParticle(Particle.END_ROD, c, 600, 0.5, 0.5, 0.5, 1.5);
                        }
                    });
                    return true;
                }));

        r.add(Power.active("repulse", "Repulse", Material.SLIME_BALL, TELEKINESIS, 5,
                "Blast everything around you far away.", p -> {
                    for (Entity e : p.getNearbyEntities(16, 16, 16)) {
                        if (e instanceof LivingEntity || e instanceof org.bukkit.entity.Projectile) Fx.knock(e, p.getLocation(), 3.2, 1.2);
                    }
                    Fx.sound(p.getLocation(), Sound.ENTITY_WIND_CHARGE_WIND_BURST, 3f, 0.6f);
                    p.getWorld().spawnParticle(Particle.EXPLOSION, p.getLocation(), 12, 3, 1, 3, 0);
                    return true;
                }));

        r.add(Power.active("pull", "Divine Pull", Material.LEAD, TELEKINESIS, 5,
                "Drag every creature around you to your feet.", p -> {
                    for (LivingEntity e : Fx.nearby(p.getLocation(), 30, p)) Fx.pull(e, p.getLocation(), 2.2);
                    Fx.sound(p.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 2f, 0.5f);
                    return true;
                }));

        r.add(Power.active("fling", "Fling", Material.FIREWORK_STAR, TELEKINESIS, 4,
                "Launch a creature high into the sky.", p -> {
                    LivingEntity e = Fx.targetEntity(p, 60);
                    if (e == null) return false;
                    e.setVelocity(new Vector(0, 4.5, 0));
                    Fx.sound(e.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 2f, 0.6f);
                    Fx.repeat(20, 1, i -> e.getWorld().spawnParticle(Particle.CLOUD, e.getLocation(), 3, 0.2, 0.2, 0.2, 0));
                    return true;
                }));

        r.add(Power.active("crush", "Crush", Material.IRON_BLOCK, TELEKINESIS, 6,
                "Slam a creature into the ground with crushing force.", p -> {
                    LivingEntity e = Fx.targetEntity(p, 60);
                    if (e == null) return false;
                    e.setVelocity(new Vector(0, -5, 0));
                    Fx.later(5, () -> {
                        Fx.damage(e, 18, p);
                        Location l = e.getLocation();
                        l.getWorld().spawnParticle(Particle.BLOCK, l, 60, 1, 0.2, 1, 0, l.clone().subtract(0, 1, 0).getBlock().getBlockData());
                        Fx.sound(l, Sound.BLOCK_ANVIL_LAND, 2f, 0.4f);
                        if (Fx.destructionAllowed())
                            for (Block b : Fx.sphere(l.clone().subtract(0, 1, 0), 2, false)) if (b.getY() < l.getBlockY() && Fx.breakable(b)) b.setType(Material.AIR, false);
                    });
                    return true;
                }));

        r.add(Power.active("orbiting_debris", "Orbiting Debris", Material.COBBLESTONE, TELEKINESIS, 18,
                "Pull rocks out of the ground to orbit you, then fire them at your enemies.", p -> {
                    if (!Fx.destructionAllowed()) return false;
                    List<FallingBlock> rocks = new ArrayList<>();
                    for (int k = 0; k < 40 && rocks.size() < 24; k++) {
                        Block top = p.getWorld().getHighestBlockAt(Fx.randomAround(p.getLocation(), 9));
                        if (!Fx.breakable(top) || !top.getType().isSolid()) continue;
                        Material m = top.getType();
                        top.setType(Material.AIR, false);
                        FallingBlock fb = p.getWorld().spawnFallingBlock(top.getLocation().add(0.5, 0.5, 0.5), m.createBlockData());
                        fb.setGravity(false);
                        fb.setDropItem(false);
                        fb.setHurtEntities(true);
                        rocks.add(fb);
                    }
                    if (rocks.isEmpty()) return false;
                    Fx.sound(p.getLocation(), Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 2f, 0.5f);
                    Fx.repeat(120, 1, i -> {
                        for (int k = 0; k < rocks.size(); k++) {
                            FallingBlock fb = rocks.get(k);
                            if (!fb.isValid()) continue;
                            if (i < 119) {
                                double a = i * 0.12 + k * Math.PI * 2 / rocks.size();
                                Location to = p.getLocation().add(Math.cos(a) * 3.5, 1 + (k % 3) * 0.8, Math.sin(a) * 3.5);
                                Fx.pull(fb, to, Math.min(1.5, to.distance(fb.getLocation())));
                                fb.setTicksLived(1);
                            } else {
                                LivingEntity target = null;
                                double best = 40;
                                for (LivingEntity e : Fx.nearby(fb.getLocation(), 40, p)) {
                                    double d = e.getLocation().distance(fb.getLocation());
                                    if (d < best) { best = d; target = e; }
                                }
                                fb.setGravity(true);
                                Vector v = target != null
                                        ? target.getEyeLocation().toVector().subtract(fb.getLocation().toVector()).normalize().multiply(2.2)
                                        : Fx.dir(p).multiply(2.2);
                                fb.setVelocity(v);
                                Keys.tag(fb, OmnipotencePlugin.get().keys().thrown, p.getUniqueId().toString());
                                if (k % 3 == 0) Keys.tag(fb, OmnipotencePlugin.get().keys().boom, p.getUniqueId().toString());
                            }
                        }
                    });
                    return true;
                }));
    }
}
