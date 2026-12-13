package me.omnipotence.power;

import me.omnipotence.Fx;
import me.omnipotence.OmnipotencePlugin;
import me.omnipotence.TempBlocks;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.AreaEffectCloud;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.SmallFireball;
import org.bukkit.entity.Snowball;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import static me.omnipotence.power.Power.Category.ELEMENTS;

final class ElementPowers {

    private ElementPowers() {}

    private static TempBlocks temp() {
        return OmnipotencePlugin.get().tempBlocks();
    }

    static void register(PowerRegistry r) {

        r.add(Power.active("smite", "Smite", Material.LIGHTNING_ROD, ELEMENTS, 1,
                "Call down a bolt of lightning where you look.", p -> {
                    LivingEntity e = Fx.targetEntity(p, 120);
                    Location t = e != null ? e.getLocation() : Fx.targetLoc(p, 150);
                    Fx.lightning(t, p);
                    return true;
                }));

        r.add(Power.active("lightning_storm", "Lightning Storm", Material.TRIDENT, ELEMENTS, 15,
                "Twenty bolts of lightning tear through an area.", p -> {
                    Location t = Fx.targetLoc(p, 150);
                    t.getWorld().setStorm(true);
                    Fx.repeat(40, 3, i -> Fx.lightning(Fx.ground(Fx.randomAround(t, 22)), p));
                    return true;
                }));

        r.add(Power.active("flamethrower", "Flamethrower", Material.BLAZE_POWDER, ELEMENTS, 6,
                "Breathe a torrent of fire for 2 seconds.", p -> {
                    Fx.sound(p.getLocation(), Sound.ITEM_FIRECHARGE_USE, 2f, 0.6f);
                    Fx.repeat(40, 1, i -> {
                        Location eye = Fx.eye(p);
                        Vector d = Fx.dir(p);
                        for (int k = 1; k <= 12; k++) {
                            Location l = eye.clone().add(d.clone().multiply(k));
                            double s = k * 0.09;
                            l.getWorld().spawnParticle(k > 8 ? Particle.SOUL_FIRE_FLAME : Particle.FLAME, l, 3, s, s, s, 0.02);
                        }
                        if (i % 4 == 0) {
                            for (LivingEntity e : Fx.nearby(eye, 13, p)) {
                                Vector to = e.getEyeLocation().toVector().subtract(eye.toVector());
                                if (to.length() > 13 || to.normalize().angle(d) > 0.45) continue;
                                e.setFireTicks(80);
                                Fx.damage(e, 3, p);
                            }
                        }
                        if (i % 8 == 0 && Fx.destructionAllowed()) {
                            Block b = Fx.targetBlock(p, 12);
                            if (b != null && b.getRelative(BlockFace.UP).getType().isAir()) b.getRelative(BlockFace.UP).setType(Material.FIRE);
                        }
                        if (i % 10 == 0) Fx.sound(p.getLocation(), Sound.BLOCK_FIRE_AMBIENT, 2f, 1f);
                    });
                    return true;
                }));

        r.add(Power.active("freeze_ray", "Freeze Ray", Material.PACKED_ICE, ELEMENTS, 5,
                "An icy beam that freezes creatures and the ground solid.", p -> {
                    Fx.sound(p.getLocation(), Sound.BLOCK_GLASS_BREAK, 2f, 1.6f);
                    Location end = Fx.beam(p, 50, 0.5, true, l -> {
                        l.getWorld().spawnParticle(Particle.SNOWFLAKE, l, 2, 0.1, 0.1, 0.1, 0);
                        Fx.dust(l, Color.fromRGB(140, 220, 255), 1.2f, 1, 0.05);
                        for (LivingEntity e : Fx.nearby(l, 1, p)) {
                            e.setFreezeTicks(300);
                            Fx.effect(e, PotionEffectType.SLOWNESS, 100, 4);
                            Fx.damage(e, 6, p);
                        }
                    });
                    for (Block b : Fx.sphere(end, 3, false)) {
                        if (b.getType() == Material.WATER) temp().set(b, Material.ICE, 30);
                        else if (b.getType().isSolid() && Fx.breakable(b) && b.getRelative(BlockFace.UP).getType().isAir())
                            temp().set(b, Material.PACKED_ICE, 30);
                    }
                    return true;
                }));

        r.add(Power.active("ice_prison", "Ice Prison", Material.ICE, ELEMENTS, 10,
                "Trap a creature inside a shell of solid ice.", p -> {
                    LivingEntity e = Fx.targetEntity(p, 60);
                    if (e == null) return false;
                    Location c = e.getLocation().add(0, 1, 0);
                    for (Block b : Fx.sphere(c, 2, true)) if (b.getType().isAir()) temp().set(b, Material.ICE, 10);
                    e.setFreezeTicks(200);
                    Fx.effect(e, PotionEffectType.SLOWNESS, 200, 6);
                    Fx.sound(c, Sound.BLOCK_GLASS_PLACE, 2f, 0.5f);
                    return true;
                }));

        r.add(Power.active("inferno_ring", "Ring of Fire", Material.CAMPFIRE, ELEMENTS, 10,
                "Surround yourself with a wall of fire.", p -> {
                    Location c = p.getLocation();
                    for (int rad = 5; rad <= 7; rad++) {
                        for (int i = 0; i < rad * 8; i++) {
                            double a = Math.PI * 2 * i / (rad * 8);
                            Block b = c.clone().add(Math.cos(a) * rad, 0, Math.sin(a) * rad).getBlock();
                            for (int dy = -2; dy <= 2; dy++) {
                                Block x = b.getRelative(0, dy, 0);
                                if (x.getType().isAir() && x.getRelative(BlockFace.DOWN).getType().isSolid()) { temp().set(x, Material.FIRE, 8); break; }
                            }
                        }
                    }
                    Fx.sound(c, Sound.ITEM_FIRECHARGE_USE, 3f, 0.5f);
                    for (LivingEntity e : Fx.nearby(c, 7, p)) e.setFireTicks(100);
                    return true;
                }));

        r.add(Power.active("volcano", "Volcano", Material.MAGMA_BLOCK, ELEMENTS, 30,
                "Raise an erupting volcano out of the ground.", p -> {
                    Location t = Fx.ground(Fx.targetLoc(p, 120));
                    for (int y = 0; y < 6; y++) {
                        int rad = 6 - y;
                        for (int x = -rad; x <= rad; x++) for (int z = -rad; z <= rad; z++) {
                            if (x * x + z * z > rad * rad) continue;
                            Block b = t.clone().add(x, y, z).getBlock();
                            if (b.getType().isAir()) temp().set(b, (x == 0 && z == 0) ? Material.LAVA : Material.MAGMA_BLOCK, 40);
                        }
                    }
                    Location top = t.clone().add(0, 7, 0);
                    Fx.sound(t, Sound.ENTITY_GENERIC_EXPLODE, 4f, 0.4f);
                    Fx.repeat(60, 2, i -> {
                        top.getWorld().spawnParticle(Particle.LAVA, top, 10, 0.6, 0.3, 0.6, 0);
                        top.getWorld().spawnParticle(Particle.LARGE_SMOKE, top, 6, 0.5, 0.5, 0.5, 0.05);
                        FallingBlock fb = top.getWorld().spawnFallingBlock(top, Material.MAGMA_BLOCK.createBlockData());
                        fb.setDropItem(false);
                        fb.setHurtEntities(true);
                        fb.setVelocity(new Vector(Fx.rng().nextDouble(-0.6, 0.6), 1 + Fx.rng().nextDouble(), Fx.rng().nextDouble(-0.6, 0.6)));
                        if (i % 5 == 0) {
                            SmallFireball f = top.getWorld().spawn(top, SmallFireball.class);
                            f.setShooter(p);
                            f.setVelocity(new Vector(Fx.rng().nextDouble(-0.8, 0.8), 0.9, Fx.rng().nextDouble(-0.8, 0.8)));
                        }
                        for (LivingEntity e : Fx.nearby(t, 8, p)) e.setFireTicks(60);
                    });
                    return true;
                }));

        r.add(Power.active("tsunami", "Tsunami", Material.WATER_BUCKET, ELEMENTS, 20,
                "A giant wave rolls forward and sweeps everything away.", p -> {
                    Vector d = p.getLocation().getDirection().setY(0);
                    if (d.lengthSquared() < 0.01) d = new Vector(1, 0, 0);
                    d.normalize();
                    Vector side = new Vector(-d.getZ(), 0, d.getX());
                    Location start = p.getLocation().add(d.clone().multiply(3));
                    final Vector dir = d;
                    Fx.sound(start, Sound.WEATHER_RAIN_ABOVE, 4f, 0.5f);
                    Fx.repeat(30, 2, i -> {
                        Location front = start.clone().add(dir.clone().multiply(i));
                        for (int w = -14; w <= 14; w++) {
                            Location col = Fx.ground(front.clone().add(side.clone().multiply(w)));
                            for (int h = 0; h < 8; h++) {
                                Block b = col.clone().add(0, h, 0).getBlock();
                                if (b.getType().isAir()) temp().set(b, Material.WATER, 2);
                            }
                            col.getWorld().spawnParticle(Particle.SPLASH, col.clone().add(0, 5, 0), 4, 0.5, 0.2, 0.5, 0);
                        }
                        for (LivingEntity e : Fx.nearby(front, 15, p)) e.setVelocity(dir.clone().multiply(1.5).setY(0.5));
                    });
                    return true;
                }));

        r.add(Power.active("tornado", "Tornado", Material.WIND_CHARGE, ELEMENTS, 20,
                "Summon a tornado that sucks up everything nearby.", p -> {
                    Location base = Fx.ground(Fx.targetLoc(p, 100));
                    Fx.repeat(160, 1, i -> {
                        Location c = base.clone().add(Math.sin(i / 20.0) * 4, 0, Math.cos(i / 25.0) * 4);
                        for (int y = 0; y < 32; y += 2) {
                            double rad = 0.6 + y * 0.45;
                            Fx.dust(c.clone().add(Math.cos(i * 0.5 + y + 2) * rad, y, Math.sin(i * 0.5 + y + 2) * rad), Fx.rainbow(y / 32.0 + i / 60.0), 2f, 1, 0.1);
                            double a = i * 0.5 + y;
                            Location l = c.clone().add(Math.cos(a) * rad, y, Math.sin(a) * rad);
                            l.getWorld().spawnParticle(Particle.CLOUD, l, 2, 0.2, 0.2, 0.2, 0.01);
                        }
                        for (LivingEntity e : Fx.nearby(c, 16, p)) {
                            Vector in = c.toVector().subtract(e.getLocation().toVector()).setY(0);
                            Vector spin = new Vector(-in.getZ(), 0, in.getX());
                            if (in.lengthSquared() > 0.01) in.normalize().multiply(0.3);
                            if (spin.lengthSquared() > 0.01) spin.normalize().multiply(0.5);
                            e.setVelocity(in.add(spin).setY(e.getLocation().getY() - c.getY() < 16 ? 0.45 : 0.05));
                            if (i % 20 == 0) Fx.damage(e, 2, p);
                        }
                        if (i % 10 == 0) Fx.sound(c, Sound.ENTITY_BREEZE_WIND_BURST, 2f, 0.5f);
                        if (i % 6 == 0 && Fx.destructionAllowed()) {
                            Block top = c.getWorld().getHighestBlockAt(Fx.randomAround(c, 6));
                            if (Fx.breakable(top)) {
                                Material m = top.getType();
                                top.setType(Material.AIR, false);
                                FallingBlock fb = c.getWorld().spawnFallingBlock(top.getLocation().add(0.5, 0.5, 0.5), m.createBlockData());
                                fb.setDropItem(false);
                                fb.setVelocity(new Vector(Fx.rng().nextDouble(-0.8, 0.8), 1.4, Fx.rng().nextDouble(-0.8, 0.8)));
                            }
                        }
                    });
                    return true;
                }));

        r.add(Power.active("ice_age", "Ice Age", Material.BLUE_ICE, ELEMENTS, 40,
                "Freeze the world around you for a minute.", p -> {
                    Location c = p.getLocation();
                    for (Block b : Fx.surface(c, 26)) {
                        if (b.getType() == Material.WATER) temp().set(b, Material.ICE, 60);
                        else if (b.getType() == Material.LAVA) temp().set(b, Material.OBSIDIAN, 60);
                        else if (b.getType().isSolid() && Fx.breakable(b)) temp().set(b, Material.SNOW_BLOCK, 60);
                    }
                    for (LivingEntity e : Fx.nearby(c, 26, p)) {
                        e.setFreezeTicks(400);
                        Fx.effect(e, PotionEffectType.SLOWNESS, 200, 2);
                    }
                    c.getWorld().spawnParticle(Particle.SNOWFLAKE, c, 400, 15, 5, 15, 0.05);
                    Fx.sound(c, Sound.BLOCK_POWDER_SNOW_PLACE, 4f, 0.5f);
                    return true;
                }));

        r.add(Power.active("blizzard", "Blizzard", Material.POWDER_SNOW_BUCKET, ELEMENTS, 15,
                "A freezing blizzard batters an area for 6 seconds.", p -> {
                    Location t = Fx.targetLoc(p, 120);
                    Fx.repeat(60, 2, i -> {
                        t.getWorld().spawnParticle(Particle.SNOWFLAKE, t.clone().add(0, 6, 0), 60, 10, 4, 10, 0.05);
                        for (int k = 0; k < 4; k++) {
                            Location from = Fx.randomAround(t, 12).add(0, 15, 0);
                            Snowball s = from.getWorld().spawn(from, Snowball.class);
                            s.setShooter(p);
                            s.setVelocity(new Vector(0.3, -1.4, 0.1));
                        }
                        for (LivingEntity e : Fx.nearby(t, 12, p)) {
                            e.setFreezeTicks(Math.min(e.getMaxFreezeTicks() + 100, e.getFreezeTicks() + 10));
                            Fx.quietEffect(e, PotionEffectType.SLOWNESS, 40, 2);
                        }
                    });
                    return true;
                }));

        r.add(Power.active("poison_cloud", "Plague Cloud", Material.SPIDER_EYE, ELEMENTS, 15,
                "Release a huge cloud of deadly poison.", p -> {
                    Location t = Fx.ground(Fx.targetLoc(p, 100));
                    t.getWorld().spawn(t, AreaEffectCloud.class, cl -> {
                        cl.setSource(p);
                        cl.setRadius(7f);
                        cl.setDuration(240);
                        cl.setColor(Color.fromRGB(80, 200, 60));
                        cl.addCustomEffect(new PotionEffect(PotionEffectType.POISON, 160, 2), true);
                        cl.addCustomEffect(new PotionEffect(PotionEffectType.WITHER, 100, 0), true);
                    });
                    Fx.sound(t, Sound.ENTITY_SPLASH_POTION_BREAK, 3f, 0.5f);
                    return true;
                }));

        r.add(Power.active("solar_flare", "Solar Flare", Material.SUNFLOWER, ELEMENTS, 20,
                "Explode with blinding light, burning everything near you.", p -> {
                    Location c = p.getLocation().add(0, 1, 0);
                    c.getWorld().spawnParticle(Particle.END_ROD, c, 300, 0.5, 0.5, 0.5, 0.6);
                    Fx.dust(c, Color.fromRGB(255, 250, 200), 4f, 80, 4);
                    Fx.sound(c, Sound.BLOCK_BEACON_ACTIVATE, 4f, 2f);
                    Fx.sound(c, Sound.ENTITY_GENERIC_EXPLODE, 2f, 2f);
                    for (LivingEntity e : Fx.nearby(c, 30, p)) {
                        Fx.effect(e, PotionEffectType.BLINDNESS, 120, 0);
                        Fx.effect(e, PotionEffectType.GLOWING, 200, 0);
                        e.setFireTicks(80);
                        Fx.damage(e, 6, p);
                    }
                    return true;
                }));
    }
}
