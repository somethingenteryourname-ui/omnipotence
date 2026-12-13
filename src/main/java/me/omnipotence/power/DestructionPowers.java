package me.omnipotence.power;

import me.omnipotence.Fx;
import me.omnipotence.Keys;
import me.omnipotence.OmnipotencePlugin;
import me.omnipotence.Text;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.DragonFireball;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.LargeFireball;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.entity.WitherSkull;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.Set;

import static me.omnipotence.power.Power.Category.DESTRUCTION;

final class DestructionPowers {

    private DestructionPowers() {}

    static void register(PowerRegistry r) {

        r.add(Power.active("annihilation_beam", "Annihilation Beam", Material.END_CRYSTAL, DESTRUCTION, 10,
                "A colossal rainbow beam that blows apart everything in its path.", p -> {
                    Fx.sound(p.getLocation(), Sound.ENTITY_WARDEN_SONIC_BOOM, 4f, 0.5f);
                    Fx.sound(p.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 4f, 0.5f);
                    Location start = Fx.eye(p);
                    Vector d = Fx.dir(p);
                    Fx.repeat(16, 1, i -> {
                        for (int s = 0; s < 10; s++) {
                            double dist = i * 10 + s + 1;
                            Location l = start.clone().add(d.clone().multiply(dist));
                            Fx.dust(l, Fx.rainbow(dist / 40.0), 4f, 10, 1.3);
                            Fx.dust(l, org.bukkit.Color.WHITE, 2.5f, 4, 0.4);
                            l.getWorld().spawnParticle(Particle.END_ROD, l, 4, 1.2, 1.2, 1.2, 0.05);
                            if (((int) dist) % 5 == 0) Fx.explode(l, 6f, false, p);
                            for (LivingEntity e : Fx.nearby(l, 4.5, p)) Fx.damage(e, 30, p);
                        }
                    });
                    return true;
                }));

        r.add(Power.active("laser_eyes", "Laser Eyes", Material.REDSTONE_TORCH, DESTRUCTION, 2,
                "Burning red lasers shoot from your eyes.", p -> {
                    Fx.sound(p.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, 1.5f, 2f);
                    Location end = Fx.beam(p, 60, 0.5, true, l -> {
                        Fx.dust(l, Color.RED, 1.2f, 1, 0);
                        for (LivingEntity e : Fx.nearby(l, 0.9, p)) { Fx.damage(e, 12, p); e.setFireTicks(100); }
                    });
                    Block above = end.getBlock();
                    if (above.getType().isAir() && above.getRelative(BlockFace.DOWN).getType().isSolid()) above.setType(Material.FIRE);
                    end.getWorld().spawnParticle(Particle.LAVA, end, 6, 0.2, 0.2, 0.2, 0);
                    return true;
                }));

        r.add(Power.active("disintegration_ray", "Disintegration Ray", Material.ECHO_SHARD, DESTRUCTION, 12,
                "Erases a tunnel of blocks and creatures from existence.", p -> {
                    Fx.sound(p.getLocation(), Sound.ENTITY_ILLUSIONER_CAST_SPELL, 3f, 0.6f);
                    Location start = Fx.eye(p);
                    Vector d = Fx.dir(p);
                    Fx.repeat(10, 1, i -> {
                        for (int s = 0; s < 5; s++) {
                            Location l = start.clone().add(d.clone().multiply(i * 5 + s + 1));
                            l.getWorld().spawnParticle(Particle.SQUID_INK, l, 6, 1, 1, 1, 0.01);
                            l.getWorld().spawnParticle(Particle.REVERSE_PORTAL, l, 10, 1, 1, 1, 0.05);
                            if (Fx.destructionAllowed()) {
                                for (Block b : Fx.sphere(l, 2, false)) if (Fx.breakable(b)) b.setType(Material.AIR, false);
                            }
                            for (LivingEntity e : Fx.nearby(l, 2.5, p)) Fx.damage(e, 25, p);
                        }
                    });
                    return true;
                }));

        r.add(Power.active("sonic_boom", "Sonic Scream", Material.SCULK_SHRIEKER, DESTRUCTION, 4,
                "A Warden-style sonic boom that passes through walls.", p -> {
                    Fx.sound(p.getLocation(), Sound.ENTITY_WARDEN_SONIC_BOOM, 3f, 1f);
                    Vector d = Fx.dir(p);
                    Set<LivingEntity> hit = new HashSet<>();
                    Fx.beam(p, 35, 1, false, l -> {
                        l.getWorld().spawnParticle(Particle.SONIC_BOOM, l, 1, 0, 0, 0, 0);
                        for (LivingEntity e : Fx.nearby(l, 1.8, p)) if (hit.add(e)) {
                            Fx.damage(e, 20, p);
                            e.setVelocity(d.clone().multiply(2.5).setY(0.6));
                        }
                    });
                    return true;
                }));

        r.add(Power.active("nuke", "Divine Nuke", Material.TNT_MINECART, DESTRUCTION, 90,
                "After a 5 second countdown, a catastrophic explosion.", p -> {
                    Location t = Fx.targetLoc(p, 150);
                    Text.broadcast("<red><bold>☢ A DIVINE NUKE IS FALLING ☢</bold> <gray>near " + t.getBlockX() + ", " + t.getBlockZ());
                    Fx.repeat(6, 20, i -> {
                        if (i < 5) {
                            Fx.sound(t, Sound.BLOCK_NOTE_BLOCK_PLING, 6f, 0.5f + i * 0.2f);
                            Fx.ring(t, 10 - i * 2, Particle.FLAME, 60);
                            for (Player pl : t.getWorld().getPlayers()) if (pl.getLocation().distance(t) < 80)
                                Text.title(pl, "<red><bold>☢ " + (5 - i), "<gray>RUN", 0, 22, 0);
                            return;
                        }
                        float max = Fx.clampPower(100);
                        Fx.explode(t, max, true, p);
                        for (int ring = 1; ring <= 2; ring++) for (int k = 0; k < 8 * ring; k++) {
                            double a = Math.PI * 2 * k / (8 * ring);
                            Fx.explode(t.clone().add(Math.cos(a) * 10 * ring, 0, Math.sin(a) * 10 * ring), max * 0.5f, true, p);
                        }
                        t.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, t, 10, 4, 4, 4, 0);
                        Fx.repeat(30, 2, h -> {
                            Location col = t.clone().add(0, h, 0);
                            col.getWorld().spawnParticle(Particle.LARGE_SMOKE, col, 15, 1.5, 0.5, 1.5, 0.02);
                            col.getWorld().spawnParticle(Particle.FLAME, col, 8, 1.5, 0.5, 1.5, 0.02);
                            if (h > 22) col.getWorld().spawnParticle(Particle.CLOUD, col, 40, 6, 1, 6, 0.05);
                        });
                        for (LivingEntity e : Fx.nearby(t, 40, p)) Fx.damage(e, 40, p);
                    });
                    return true;
                }));

        r.add(Power.active("orbital_strike", "Orbital Strike", Material.LIGHTNING_ROD, DESTRUCTION, 15,
                "A column of explosions hammers down from the sky.", p -> {
                    Location t = Fx.targetLoc(p, 150);
                    Fx.repeat(40, 1, i -> {
                        Location top = t.clone().add(0, 40 - i, 0);
                        top.getWorld().spawnParticle(Particle.END_ROD, top, 6, 0.3, 0.3, 0.3, 0.02);
                        if (i % 4 == 3) Fx.explode(t.clone().add(0, 30 - i * 0.75, 0), 7f, false, p);
                    });
                    return true;
                }));

        r.add(Power.active("meteor", "Meteor", Material.MAGMA_BLOCK, DESTRUCTION, 12,
                "Drop a flaming meteor from the sky.", p -> {
                    Location t = Fx.targetLoc(p, 150);
                    dropMeteor(p, t.clone().add(0, 60, 0), 8f);
                    Fx.sound(t, Sound.ENTITY_ENDER_DRAGON_GROWL, 4f, 0.5f);
                    return true;
                }));

        r.add(Power.active("meteor_shower", "Meteor Shower", Material.FIRE_CORAL_BLOCK, DESTRUCTION, 25,
                "A storm of meteors rains down on an area.", p -> {
                    Location t = Fx.targetLoc(p, 150);
                    Fx.repeat(32, 3, i -> dropMeteor(p, Fx.randomAround(t, 28).add(0, 50 + Fx.rng().nextInt(20), 0), 3.5f));
                    return true;
                }));

        r.add(Power.active("tnt_rain", "TNT Rain", Material.TNT, DESTRUCTION, 20,
                "It's raining TNT.", p -> {
                    Location t = Fx.targetLoc(p, 120);
                    Fx.repeat(45, 2, i -> {
                        Location l = Fx.randomAround(t, 18).add(0, 25, 0);
                        l.getWorld().spawn(l, TNTPrimed.class, tnt -> {
                            tnt.setSource(p);
                            tnt.setFuseTicks(60 + Fx.rng().nextInt(30));
                            Keys.tag(tnt, OmnipotencePlugin.get().keys().minion, p.getUniqueId().toString());
                        });
                    });
                    return true;
                }));

        r.add(Power.active("crater", "Crater", Material.COARSE_DIRT, DESTRUCTION, 8,
                "Instantly blasts a huge crater where you look.", p -> {
                    Block b = Fx.targetBlock(p, 120);
                    if (b == null) return false;
                    Location c = b.getLocation();
                    c.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, c, 6, 3, 2, 3, 0);
                    Fx.sound(c, Sound.ENTITY_GENERIC_EXPLODE, 5f, 0.5f);
                    if (Fx.destructionAllowed()) for (Block x : Fx.sphere(c, 11, false)) if (Fx.breakable(x)) x.setType(Material.AIR, false);
                    Fx.burst(c, 14f);
                    for (LivingEntity e : Fx.nearby(c, 14, p)) { Fx.damage(e, 18, p); Fx.knock(e, c, 1.5, 1); }
                    return true;
                }));

        r.add(Power.active("earthquake", "Earthquake", Material.CRACKED_STONE_BRICKS, DESTRUCTION, 20,
                "The ground around you shatters and flies into the air.", p -> {
                    Location c = p.getLocation();
                    Fx.repeat(16, 5, i -> {
                        Fx.sound(c, Sound.ENTITY_GENERIC_EXPLODE, 2f, 0.3f);
                        Fx.sound(c, Sound.BLOCK_ANVIL_LAND, 1f, 0.3f);
                        if (Fx.destructionAllowed()) {
                            for (int k = 0; k < 8; k++) {
                                Block top = c.getWorld().getHighestBlockAt(Fx.randomAround(c, 32));
                                if (!Fx.breakable(top) || top.getLocation().distance(p.getLocation()) < 3) continue;
                                Material m = top.getType();
                                top.setType(Material.AIR, false);
                                FallingBlock fb = c.getWorld().spawnFallingBlock(top.getLocation().add(0.5, 0.2, 0.5), m.createBlockData());
                                fb.setDropItem(false);
                                fb.setHurtEntities(true);
                                fb.setVelocity(new Vector(Fx.rng().nextDouble(-0.3, 0.3), 0.6 + Fx.rng().nextDouble() * 0.6, Fx.rng().nextDouble(-0.3, 0.3)));
                            }
                        }
                        for (LivingEntity e : Fx.nearby(c, 32, p)) {
                            if (!e.isOnGround()) continue;
                            Fx.damage(e, 3, p);
                            e.setVelocity(e.getVelocity().add(new Vector(Fx.rng().nextDouble(-0.3, 0.3), 0.45, Fx.rng().nextDouble(-0.3, 0.3))));
                            if (e instanceof Player pl) Fx.quietEffect(pl, PotionEffectType.NAUSEA, 120, 0);
                        }
                    });
                    return true;
                }));

        r.add(Power.active("shockwave", "Shockwave", Material.BELL, DESTRUCTION, 6,
                "A ring of force bursts out from you.", p -> {
                    Location c = p.getLocation();
                    Set<LivingEntity> hit = new HashSet<>();
                    Fx.sound(c, Sound.ENTITY_WIND_CHARGE_WIND_BURST, 3f, 0.5f);
                    Fx.repeat(26, 1, i -> {
                        double rad = i + 1;
                        Fx.ring(c, rad, Particle.CLOUD, (int) (rad * 8));
                        Fx.rainbowRing(c.clone().add(0, 0.6, 0), rad, (int) (rad * 6), 2f);
                        for (LivingEntity e : Fx.nearby(c, rad + 1, p)) {
                            if (e.getLocation().distance(c) < rad - 1.5 || !hit.add(e)) continue;
                            Fx.damage(e, 8, p);
                            Fx.knock(e, c, 1.8, 0.6);
                        }
                    });
                    return true;
                }));

        r.add(Power.active("ground_pound", "Ground Pound", Material.HEAVY_CORE, DESTRUCTION, 8,
                "Slam into the ground like a meteor.", p -> {
                    if (p.isOnGround()) p.setVelocity(new Vector(0, 1.8, 0));
                    Fx.later(p.isOnGround() ? 12 : 1, () -> {
                        p.setFlying(false);
                        p.setVelocity(new Vector(0, -4, 0));
                        final boolean[] done = {false};
                        Fx.repeat(80, 1, i -> {
                            if (done[0]) return;
                            p.getWorld().spawnParticle(Particle.FLAME, p.getLocation(), 6, 0.3, 0.3, 0.3, 0.02);
                            if (!p.isOnGround() && i < 79) { p.setVelocity(new Vector(0, -4, 0)); return; }
                            done[0] = true;
                            Location c = p.getLocation();
                            c.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, c, 3, 1, 0.5, 1, 0);
                            Fx.sound(c, Sound.ENTITY_GENERIC_EXPLODE, 4f, 0.6f);
                            if (Fx.destructionAllowed())
                                for (Block b : Fx.sphere(c.clone().subtract(0, 2, 0), 3, false)) if (Fx.breakable(b) && b.getY() < c.getBlockY()) b.setType(Material.AIR, false);
                            for (LivingEntity e : Fx.nearby(c, 9, p)) { Fx.damage(e, 14, p); Fx.knock(e, c, 1.6, 0.9); }
                        });
                    });
                    return true;
                }));

        r.add(Power.active("chain_lightning", "Chain Lightning", Material.COPPER_BLOCK, DESTRUCTION, 6,
                "Lightning leaps from target to target.", p -> {
                    LivingEntity first = Fx.targetEntity(p, 50);
                    if (first == null) return false;
                    Set<LivingEntity> hit = new HashSet<>();
                    LivingEntity[] cur = {first};
                    hit.add(first);
                    Fx.repeat(7, 4, i -> {
                        if (cur[0] == null) return;
                        Fx.lightning(cur[0].getLocation(), p);
                        Fx.damage(cur[0], 8, p);
                        LivingEntity next = null;
                        double best = 12;
                        for (LivingEntity e : Fx.nearby(cur[0].getLocation(), 12, p)) {
                            double d = e.getLocation().distance(cur[0].getLocation());
                            if (!hit.contains(e) && d < best) { best = d; next = e; }
                        }
                        if (next != null) {
                            Location a = cur[0].getEyeLocation(), b = next.getEyeLocation();
                            Vector step = b.toVector().subtract(a.toVector()).multiply(1 / 10.0);
                            for (int k = 0; k < 10; k++) a.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, a.add(step), 3, 0.05, 0.05, 0.05, 0);
                            hit.add(next);
                        }
                        cur[0] = next;
                    });
                    return true;
                }));

        r.add(Power.active("wither_barrage", "Wither Barrage", Material.WITHER_SKELETON_SKULL, DESTRUCTION, 8,
                "Fire a volley of exploding wither skulls.", p -> {
                    Fx.sound(p.getLocation(), Sound.ENTITY_WITHER_SHOOT, 2f, 0.8f);
                    Fx.repeat(10, 2, i -> {
                        Vector d = Fx.dir(p).add(new Vector(Fx.rng().nextDouble(-0.12, 0.12), Fx.rng().nextDouble(-0.08, 0.08), Fx.rng().nextDouble(-0.12, 0.12)));
                        WitherSkull s = p.launchProjectile(WitherSkull.class, d.multiply(1.5));
                        s.setCharged(i % 3 == 0);
                        s.setYield(Fx.clampPower(2.5f));
                    });
                    return true;
                }));

        r.add(Power.active("fireball", "Great Fireball", Material.FIRE_CHARGE, DESTRUCTION, 2,
                "Hurl a big ghast-style fireball.", p -> {
                    LargeFireball f = p.launchProjectile(LargeFireball.class, Fx.dir(p).multiply(2));
                    f.setYield(Fx.clampPower(4));
                    f.setIsIncendiary(true);
                    Fx.sound(p.getLocation(), Sound.ENTITY_GHAST_SHOOT, 2f, 0.8f);
                    return true;
                }));

        r.add(Power.active("dragon_fireball", "Dragon's Breath", Material.DRAGON_HEAD, DESTRUCTION, 5,
                "Spit an Ender Dragon fireball that leaves a deadly cloud.", p -> {
                    p.launchProjectile(DragonFireball.class, Fx.dir(p).multiply(1.5));
                    Fx.sound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_SHOOT, 2f, 1f);
                    return true;
                }));

        r.add(Power.active("arrow_storm", "Arrow Storm", Material.SPECTRAL_ARROW, DESTRUCTION, 12,
                "Thousands of flaming arrows fall from the sky.", p -> {
                    Location t = Fx.targetLoc(p, 120);
                    Fx.repeat(30, 2, i -> {
                        for (int k = 0; k < 4; k++) {
                            Location from = Fx.randomAround(t, 10).add(0, 25, 0);
                            Arrow a = from.getWorld().spawnArrow(from, new Vector(0, -1, 0), 2.2f, 4f);
                            a.setShooter(p);
                            a.setDamage(6);
                            a.setFireTicks(200);
                            a.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
                            Fx.later(120, a::remove);
                        }
                    });
                    return true;
                }));

        r.add(Power.active("death_stare", "Death Stare", Material.WITHER_ROSE, DESTRUCTION, 15,
                "Look at a creature and it simply... takes 40 damage.", p -> {
                    LivingEntity e = Fx.targetEntity(p, 60);
                    if (e == null) return false;
                    Location a = Fx.eye(p);
                    Vector step = e.getEyeLocation().toVector().subtract(a.toVector()).multiply(1 / 30.0);
                    for (int k = 0; k < 30; k++) a.getWorld().spawnParticle(Particle.SCULK_SOUL, a.add(step), 1, 0, 0, 0, 0);
                    Fx.sound(e.getLocation(), Sound.ENTITY_ELDER_GUARDIAN_CURSE, 2f, 0.6f);
                    Fx.damage(e, 40, p);
                    return true;
                }));

        r.add(Power.active("sky_laser", "Sky Laser", Material.BEACON, DESTRUCTION, 18,
                "A burning laser from the heavens melts the ground for 4 seconds.", p -> {
                    Location t = Fx.targetLoc(p, 150);
                    Fx.sound(t, Sound.BLOCK_BEACON_ACTIVATE, 5f, 0.5f);
                    Fx.repeat(40, 2, i -> {
                        for (int y = 0; y < 50; y += 2) Fx.dust(t.clone().add(0, y, 0), Fx.rainbow(y / 50.0 + i / 20.0), 2.5f, 2, 0.6);
                        t.getWorld().spawnParticle(Particle.LAVA, t, 6, 1.5, 0.2, 1.5, 0);
                        for (LivingEntity e : Fx.nearby(t, 7, p)) { Fx.damage(e, 6, p); e.setFireTicks(80); }
                        if (Fx.destructionAllowed() && i % 4 == 0) {
                            for (Block b : Fx.sphere(t.clone().subtract(0, i / 4.0 + 1, 0), 4, false)) {
                                if (!Fx.breakable(b)) continue;
                                b.setType(Fx.rng().nextInt(4) == 0 ? Material.MAGMA_BLOCK : Material.AIR, false);
                            }
                        }
                    });
                    return true;
                }));

        r.add(Power.active("starfall", "Starfall", Material.NETHER_STAR, DESTRUCTION, 25,
                "Shooting stars crash into the ground all around you.", p -> {
                    Location c = p.getLocation();
                    Fx.repeat(30, 3, i -> {
                        Location hitAt = Fx.ground(Fx.randomAround(c, 30));
                        Location sky = hitAt.clone().add(Fx.rng().nextDouble(-15, 15), 35, Fx.rng().nextDouble(-15, 15));
                        Vector step = hitAt.toVector().subtract(sky.toVector()).multiply(1 / 12.0);
                        Fx.repeat(12, 1, k -> {
                            Location l = sky.clone().add(step.clone().multiply(k));
                            l.getWorld().spawnParticle(Particle.END_ROD, l, 4, 0.1, 0.1, 0.1, 0.02);
                            l.getWorld().spawnParticle(Particle.FIREWORK, l, 2, 0.1, 0.1, 0.1, 0.02);
                            if (k == 11) Fx.explode(hitAt, 3f, false, p);
                        });
                    });
                    return true;
                }));
    }

    static void dropMeteor(Player p, Location from, float yield) {
        from.getWorld().spawn(from, LargeFireball.class, f -> {
            f.setShooter(p);
            f.setYield(Fx.clampPower(yield));
            f.setIsIncendiary(true);
            f.setDirection(new Vector(0, -1, 0));
            f.setVelocity(new Vector(Fx.rng().nextDouble(-0.1, 0.1), -1.6, Fx.rng().nextDouble(-0.1, 0.1)));
        });
    }
}
