package me.omnipotence.power;

import me.omnipotence.Fx;
import me.omnipotence.Keys;
import me.omnipotence.OmnipotencePlugin;
import me.omnipotence.TempBlocks;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Display;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.SmallFireball;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static me.omnipotence.power.Power.Category.DESTRUCTION;
import static me.omnipotence.power.Power.Category.ELEMENTS;

/** More destruction and elemental powers. */
final class ArsenalPowers {

    private ArsenalPowers() {}

    private static TempBlocks temp() {
        return OmnipotencePlugin.get().tempBlocks();
    }

    static boolean enemy(LivingEntity e, Player caster) {
        return !e.equals(caster) && !(e instanceof Player pl && (pl.getGameMode() == org.bukkit.GameMode.CREATIVE || pl.getGameMode() == org.bukkit.GameMode.SPECTATOR));
    }

    static LivingEntity nearestEnemy(Location from, Player caster, double range, Set<LivingEntity> skip) {
        LivingEntity best = null;
        double bd = range;
        for (LivingEntity e : Fx.nearby(from, range, caster)) {
            if (!enemy(e, caster) || (skip != null && skip.contains(e))) continue;
            double d = e.getLocation().distance(from);
            if (d < bd) { bd = d; best = e; }
        }
        return best;
    }

    /** A falling block that vanishes when it lands (no litter). */
    static FallingBlock vanishingBlock(Location at, Material m, Player owner) {
        FallingBlock fb = at.getWorld().spawnFallingBlock(at, m.createBlockData());
        fb.setDropItem(false);
        fb.setHurtEntities(true);
        Keys.tag(fb, OmnipotencePlugin.get().keys().vanish, owner.getUniqueId().toString());
        return fb;
    }

    static ItemDisplay display(Location at, Material item, float scale) {
        return at.getWorld().spawn(at, ItemDisplay.class, d -> {
            d.setItemStack(new ItemStack(item));
            d.setBillboard(Display.Billboard.FIXED);
            d.setTeleportDuration(1);
            d.setPersistent(false);
            d.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(scale, scale, scale), new AxisAngle4f()));
        });
    }

    static void register(PowerRegistry r) {

        // ---------------- DESTRUCTION ----------------

        r.add(Power.active("spirit_bomb", "Spirit Bomb", Material.SEA_LANTERN, DESTRUCTION, 45,
                "Gather a giant ball of energy above your head for 3 seconds, then hurl it.", p -> {
                    Fx.sound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 3f, 0.5f);
                    Location[] pos = {p.getLocation().add(0, 6, 0)};
                    Vector[] vel = {null};
                    boolean[] done = {false};
                    Fx.repeat(160, 1, i -> {
                        if (done[0]) return;
                        double rad = Math.min(4.5, 0.5 + i * 0.07);
                        if (i < 60) {
                            pos[0] = p.getLocation().add(0, 5 + rad, 0);
                            for (int k = 0; k < 4; k++) {
                                Location from = Fx.randomAround(pos[0], 12).add(0, Fx.rng().nextDouble(-6, 6), 0);
                                Fx.dust(from, Color.fromRGB(120, 200, 255), 1.2f, 1, 0);
                            }
                            if (i % 15 == 0) Fx.sound(pos[0], Sound.BLOCK_BEACON_AMBIENT, 3f, 0.5f + i / 60f);
                        } else {
                            if (vel[0] == null) { vel[0] = Fx.dir(p).multiply(1.2); Fx.sound(pos[0], Sound.ENTITY_WARDEN_SONIC_CHARGE, 3f, 0.6f); }
                            pos[0].add(vel[0]);
                            boolean hit = pos[0].getBlock().getType().isSolid() || i == 159;
                            if (!Fx.nearby(pos[0], rad, p).isEmpty()) hit = true;
                            if (hit) {
                                done[0] = true;
                                Fx.explode(pos[0], 10f, true, p);
                                pos[0].getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, pos[0], 8, 3, 3, 3, 0);
                                pos[0].getWorld().spawnParticle(Particle.END_ROD, pos[0], 300, 1, 1, 1, 1);
                                for (LivingEntity e : Fx.nearby(pos[0], 9, p)) Fx.damage(e, 30, p);
                                return;
                            }
                        }
                        for (int k = 0; k < 30; k++) {
                            Vector v = new Vector(Fx.rng().nextGaussian(), Fx.rng().nextGaussian(), Fx.rng().nextGaussian()).normalize().multiply(rad);
                            Fx.dust(pos[0].clone().add(v), k % 3 == 0 ? Color.WHITE : Color.fromRGB(90, 180, 255), 2f, 1, 0);
                        }
                    });
                    return true;
                }));

        r.add(Power.active("homing_missiles", "Seeker Missiles", Material.FIREWORK_ROCKET, DESTRUCTION, 10,
                "Launch 8 glowing missiles that hunt down the nearest enemies.", p -> {
                    Fx.sound(p.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 2f, 0.7f);
                    for (int m = 0; m < 8; m++) {
                        Location pos = p.getEyeLocation().clone();
                        Vector[] v = {new Vector(Fx.rng().nextDouble(-0.6, 0.6), 0.9, Fx.rng().nextDouble(-0.6, 0.6))};
                        Location[] at = {pos};
                        boolean[] done = {false};
                        int delay = m * 2;
                        Fx.later(delay + 1, () -> Fx.repeat(80, 1, i -> {
                            if (done[0]) return;
                            LivingEntity target = nearestEnemy(at[0], p, 50, null);
                            if (i > 6 && target != null) {
                                Vector want = target.getEyeLocation().toVector().subtract(at[0].toVector()).normalize().multiply(1.3);
                                v[0] = v[0].multiply(0.7).add(want.multiply(0.3));
                            }
                            at[0].add(v[0]);
                            Fx.dust(at[0], Fx.rainbow(i / 20.0), 1.4f, 2, 0.05);
                            at[0].getWorld().spawnParticle(Particle.FIREWORK, at[0], 1, 0, 0, 0, 0);
                            boolean hit = at[0].getBlock().getType().isSolid() || i == 79;
                            if (target != null && target.getLocation().add(0, 1, 0).distance(at[0]) < 1.5) hit = true;
                            if (hit) {
                                done[0] = true;
                                Fx.explode(at[0], 2f, false, p);
                                for (LivingEntity e : Fx.nearby(at[0], 2.5, p)) Fx.damage(e, 8, p);
                            }
                        }));
                    }
                    return true;
                }));

        r.add(Power.active("fissure", "Fissure", Material.CRACKED_DEEPSLATE_BRICKS, DESTRUCTION, 15,
                "Split the earth open in a long, deep crack in front of you.", p -> {
                    Vector d = p.getLocation().getDirection().setY(0);
                    if (d.lengthSquared() < 0.01) return false;
                    d.normalize();
                    Vector side = new Vector(-d.getZ(), 0, d.getX());
                    Location start = p.getLocation().add(d.clone().multiply(2));
                    final Vector dir = d;
                    Fx.repeat(40, 1, i -> {
                        Location c = Fx.ground(start.clone().add(dir.clone().multiply(i)));
                        Fx.sound(c, Sound.BLOCK_DEEPSLATE_BREAK, 1.5f, 0.5f);
                        c.getWorld().spawnParticle(Particle.BLOCK, c, 30, 1, 0.3, 1, 0, c.clone().subtract(0, 1, 0).getBlock().getBlockData());
                        if (Fx.destructionAllowed()) {
                            for (int w = -1; w <= 1; w++) for (int depth = 1; depth <= 9; depth++) {
                                Block b = c.clone().add(side.clone().multiply(w)).subtract(0, depth, 0).getBlock();
                                if (Fx.breakable(b)) b.setType(Material.AIR, false);
                            }
                        }
                        for (LivingEntity e : Fx.nearby(c, 2.5, p)) { Fx.damage(e, 8, p); e.setVelocity(new Vector(0, -1, 0)); }
                    });
                    return true;
                }));

        r.add(Power.active("chain_reaction", "Chain Reaction", Material.TNT, DESTRUCTION, 20,
                "Set off a chain of explosions that spreads outward from where you look.", p -> {
                    Location t = Fx.targetLoc(p, 120);
                    List<Location> front = new ArrayList<>();
                    front.add(t);
                    Fx.repeat(14, 3, i -> {
                        List<Location> next = new ArrayList<>();
                        for (Location l : front) {
                            Fx.explode(l, 3f, false, p);
                            if (next.size() < 6) next.add(Fx.ground(Fx.randomAround(l, 6)));
                        }
                        front.clear();
                        front.addAll(next);
                    });
                    return true;
                }));

        r.add(Power.active("cataclysm_ring", "Cataclysm Ring", Material.RESPAWN_ANCHOR, DESTRUCTION, 25,
                "A ring of explosions races outward from you.", p -> {
                    Location c = p.getLocation();
                    Fx.repeat(10, 3, i -> {
                        double rad = 4 + i * 2;
                        int n = 6 + i;
                        for (int k = 0; k < n; k++) {
                            double a = Math.PI * 2 * k / n + i * 0.3;
                            Fx.explode(Fx.ground(c.clone().add(Math.cos(a) * rad, 0, Math.sin(a) * rad)), 3f, false, p);
                        }
                    });
                    return true;
                }));

        r.add(Power.active("anvil_rain", "Anvil Rain", Material.ANVIL, DESTRUCTION, 12,
                "Anvils fall from the sky onto your target.", p -> {
                    Location t = Fx.targetLoc(p, 100);
                    Fx.repeat(20, 2, i -> {
                        for (int k = 0; k < 2; k++) {
                            FallingBlock fb = vanishingBlock(Fx.randomAround(t, 7).add(0, 22, 0), Material.ANVIL, p);
                            fb.setVelocity(new Vector(0, -1.5, 0));
                        }
                    });
                    return true;
                }));

        r.add(Power.active("atom_split", "Atom Splitter", Material.REDSTONE_BLOCK, DESTRUCTION, 15,
                "Split the atoms inside a creature. It explodes from within.", p -> {
                    LivingEntity e = Fx.targetEntity(p, 60);
                    if (e == null) return false;
                    e.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, e.getLocation().add(0, 1, 0), 60, 0.3, 0.6, 0.3, 0.3);
                    Fx.sound(e.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 2f, 2f);
                    Fx.later(15, () -> {
                        if (!e.isValid()) return;
                        Fx.damage(e, 20, p);
                        Fx.explode(e.getLocation().add(0, 1, 0), 3.5f, false, p);
                    });
                    return true;
                }));

        r.add(Power.active("implosion", "Implosion", Material.ENDER_EYE, DESTRUCTION, 18,
                "Crush everything around a point into one spot, then detonate it.", p -> {
                    Location c = Fx.targetLoc(p, 100).add(0, 1, 0);
                    Fx.sound(c, Sound.BLOCK_PORTAL_TRIGGER, 2f, 1.5f);
                    Fx.repeat(31, 1, i -> {
                        c.getWorld().spawnParticle(Particle.REVERSE_PORTAL, c, 30, 4, 4, 4, 0.3);
                        for (LivingEntity e : Fx.nearby(c, 14, p)) Fx.pull(e, c, 0.9);
                        if (i == 30) {
                            Fx.explode(c, 6f, false, p);
                            for (LivingEntity e : Fx.nearby(c, 5, p)) Fx.damage(e, 18, p);
                        }
                    });
                    return true;
                }));

        r.add(Power.active("hammer_throw", "Thunder Hammer", Material.MACE, DESTRUCTION, 8,
                "Throw a spinning hammer that calls lightning on whatever it hits, then flies back.", p -> {
                    ItemDisplay h = display(Fx.eye(p), Material.MACE, 1.6f);
                    Vector v = Fx.dir(p).multiply(1.6);
                    Location[] at = {Fx.eye(p)};
                    boolean[] back = {false};
                    Set<LivingEntity> hit = new HashSet<>();
                    Fx.sound(p.getLocation(), Sound.ITEM_TRIDENT_THROW, 2f, 0.5f);
                    Fx.repeat(80, 1, i -> {
                        if (!h.isValid()) return;
                        if (!back[0]) {
                            at[0].add(v);
                            if (i > 24 || at[0].getBlock().getType().isSolid()) back[0] = true;
                        } else {
                            Vector home = Fx.eye(p).toVector().subtract(at[0].toVector());
                            if (home.length() < 1.5 || i == 79) { h.remove(); Fx.sound(p.getLocation(), Sound.ITEM_TRIDENT_RETURN, 2f, 1f); return; }
                            at[0].add(home.normalize().multiply(1.8));
                        }
                        Location l = at[0].clone();
                        l.setYaw(i * 40f);
                        h.teleport(l);
                        h.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f((float) (i * 0.7), 1, 0, 0),
                                new Vector3f(1.6f, 1.6f, 1.6f), new AxisAngle4f()));
                        l.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, l, 4, 0.2, 0.2, 0.2, 0.05);
                        for (LivingEntity e : Fx.nearby(l, 1.8, p)) {
                            if (!hit.add(e)) continue;
                            Fx.lightning(e.getLocation(), p);
                            Fx.damage(e, 15, p);
                            back[0] = true;
                        }
                    });
                    return true;
                }));

        r.add(Power.active("bullet_hell", "Bullet Hell", Material.FIRE_CHARGE, DESTRUCTION, 10,
                "Spray a storm of fire bolts wherever you aim for 2 seconds.", p -> {
                    Fx.repeat(40, 1, i -> {
                        for (int k = 0; k < 2; k++) {
                            Vector d = Fx.dir(p).add(new Vector(Fx.rng().nextDouble(-0.15, 0.15), Fx.rng().nextDouble(-0.1, 0.1), Fx.rng().nextDouble(-0.15, 0.15)));
                            SmallFireball f = p.launchProjectile(SmallFireball.class, d.multiply(1.8));
                            f.setIsIncendiary(false);
                        }
                        if (i % 4 == 0) Fx.sound(p.getLocation(), Sound.ENTITY_BLAZE_SHOOT, 1f, 1.4f);
                    });
                    return true;
                }));

        // ---------------- ELEMENTS ----------------

        r.add(Power.active("ice_spikes", "Ice Spikes", Material.PACKED_ICE, ELEMENTS, 8,
                "A line of giant ice spikes bursts out of the ground toward your target.", p -> {
                    Vector d = p.getLocation().getDirection().setY(0);
                    if (d.lengthSquared() < 0.01) return false;
                    d.normalize();
                    Location start = p.getLocation();
                    final Vector dir = d;
                    Set<LivingEntity> hit = new HashSet<>();
                    Fx.repeat(14, 2, i -> {
                        Location c = Fx.ground(start.clone().add(dir.clone().multiply(3 + i * 2)));
                        int h = 2 + Fx.rng().nextInt(3);
                        for (int y = 0; y < h; y++) {
                            Block b = c.clone().add(0, y, 0).getBlock();
                            if (b.getType().isAir() || b.isReplaceable()) temp().set(b, y == h - 1 ? Material.ICE : Material.PACKED_ICE, 10);
                        }
                        c.getWorld().spawnParticle(Particle.SNOWFLAKE, c, 20, 0.5, 1, 0.5, 0.05);
                        Fx.sound(c, Sound.BLOCK_GLASS_BREAK, 1.5f, 0.6f);
                        for (LivingEntity e : Fx.nearby(c, 2, p)) {
                            if (!hit.add(e)) continue;
                            e.setVelocity(new Vector(0, 1.3, 0));
                            e.setFreezeTicks(200);
                            Fx.damage(e, 10, p);
                        }
                    });
                    return true;
                }));

        r.add(Power.active("magma_geysers", "Magma Geysers", Material.MAGMA_CREAM, ELEMENTS, 15,
                "Geysers of magma erupt under your enemies.", p -> {
                    Location t = Fx.targetLoc(p, 100);
                    List<Location> spots = new ArrayList<>();
                    for (LivingEntity e : Fx.nearby(t, 14, p)) if (enemy(e, p) && spots.size() < 6) spots.add(e.getLocation());
                    while (spots.size() < 6) spots.add(Fx.ground(Fx.randomAround(t, 10)));
                    for (Location s : spots) {
                        s.getWorld().spawnParticle(Particle.LAVA, s, 10, 0.3, 0.1, 0.3, 0);
                        Fx.later(12, () -> {
                            Fx.sound(s, Sound.BLOCK_LAVA_EXTINGUISH, 2f, 0.5f);
                            Fx.repeat(20, 1, k -> {
                                for (int y = 0; y < 10; y += 2) s.getWorld().spawnParticle(Particle.FLAME, s.clone().add(0, y + k * 0.2, 0), 4, 0.3, 0.3, 0.3, 0.05);
                                s.getWorld().spawnParticle(Particle.LAVA, s.clone().add(0, 2, 0), 3, 0.3, 1, 0.3, 0);
                            });
                            for (LivingEntity e : Fx.nearby(s, 2.5, p)) {
                                e.setVelocity(new Vector(0, 1.8, 0));
                                e.setFireTicks(120);
                                Fx.damage(e, 8, p);
                            }
                        });
                    }
                    return true;
                }));

        r.add(Power.active("thunder_dome", "Thunder Dome", Material.COPPER_BULB, ELEMENTS, 25,
                "Trap an area inside a dome of constant lightning for 5 seconds.", p -> {
                    Location c = Fx.ground(Fx.targetLoc(p, 100));
                    Fx.repeat(25, 4, i -> {
                        double a = Fx.rng().nextDouble() * Math.PI * 2;
                        Fx.lightning(Fx.ground(c.clone().add(Math.cos(a) * 10, 0, Math.sin(a) * 10)), p);
                        if (i % 3 == 0) Fx.lightning(Fx.ground(Fx.randomAround(c, 8)), p);
                        Fx.ring(c.clone().add(0, 1, 0), 10, Particle.ELECTRIC_SPARK, 60);
                        for (LivingEntity e : Fx.nearby(c, 13, p)) {
                            double d = e.getLocation().distance(c);
                            if (d > 9 && d < 11.5) { Fx.knock(e, c, -1, 0.3); Fx.damage(e, 3, p); }
                        }
                    });
                    return true;
                }));

        r.add(Power.active("hellfire_rain", "Hellfire Rain", Material.SOUL_CAMPFIRE, ELEMENTS, 15,
                "Fire rains from the sky over a wide area.", p -> {
                    Location t = Fx.targetLoc(p, 100);
                    Fx.repeat(40, 2, i -> {
                        for (int k = 0; k < 2; k++) {
                            Location l = Fx.randomAround(t, 12).add(0, 25, 0);
                            SmallFireball f = l.getWorld().spawn(l, SmallFireball.class);
                            f.setShooter(p);
                            f.setVelocity(new Vector(Fx.rng().nextDouble(-0.1, 0.1), -1.4, Fx.rng().nextDouble(-0.1, 0.1)));
                        }
                    });
                    return true;
                }));

        r.add(Power.active("whirlpool", "Whirlpool", Material.NAUTILUS_SHELL, ELEMENTS, 20,
                "A roaring whirlpool spins and drags everything down.", p -> {
                    Location c = Fx.ground(Fx.targetLoc(p, 80));
                    Fx.sound(c, Sound.BLOCK_WATER_AMBIENT, 4f, 0.5f);
                    Fx.repeat(120, 1, i -> {
                        for (int k = 0; k < 3; k++) {
                            double rad = 1 + k * 2.5;
                            double a = i * 0.35 + k;
                            c.getWorld().spawnParticle(Particle.SPLASH, c.clone().add(Math.cos(a) * rad, 0.3, Math.sin(a) * rad), 6, 0.2, 0.1, 0.2, 0.1);
                            c.getWorld().spawnParticle(Particle.BUBBLE_COLUMN_UP, c.clone().add(Math.cos(a + 3) * rad, 0.3, Math.sin(a + 3) * rad), 3, 0.1, 0.1, 0.1, 0);
                        }
                        for (LivingEntity e : Fx.nearby(c, 9, p)) {
                            if (!enemy(e, p)) continue;
                            Vector in = c.toVector().subtract(e.getLocation().toVector()).setY(0);
                            Vector spin = new Vector(-in.getZ(), 0, in.getX());
                            if (in.lengthSquared() > 0.01) in.normalize().multiply(0.25);
                            if (spin.lengthSquared() > 0.01) spin.normalize().multiply(0.45);
                            e.setVelocity(in.add(spin).setY(-0.3));
                            if (i % 20 == 0) { Fx.damage(e, 3, p); e.setRemainingAir(Math.max(0, e.getRemainingAir() - 60)); }
                        }
                    });
                    return true;
                }));

        r.add(Power.active("sandstorm", "Sandstorm", Material.SAND, ELEMENTS, 18,
                "A blinding sandstorm scours an area for 8 seconds.", p -> {
                    Location c = Fx.targetLoc(p, 100);
                    Fx.repeat(80, 2, i -> {
                        Fx.dust(c.clone().add(0, 3, 0), Color.fromRGB(220, 190, 120), 2.5f, 40, 8);
                        c.getWorld().spawnParticle(Particle.BLOCK, c.clone().add(0, 2, 0), 30, 8, 3, 8, 0, Material.SAND.createBlockData());
                        if (i % 10 == 0) {
                            vanishingBlock(Fx.randomAround(c, 10).add(0, 12, 0), Material.SAND, p);
                            Fx.sound(c, Sound.ENTITY_BREEZE_WIND_BURST, 1.5f, 0.4f);
                        }
                        if (i % 10 == 0) for (LivingEntity e : Fx.nearby(c, 12, p)) {
                            if (!enemy(e, p)) continue;
                            Fx.quietEffect(e, PotionEffectType.BLINDNESS, 40, 0);
                            Fx.quietEffect(e, PotionEffectType.SLOWNESS, 40, 1);
                            Fx.damage(e, 1.5, p);
                        }
                    });
                    return true;
                }));

        r.add(Power.active("plasma_orb", "Plasma Orb", Material.HEART_OF_THE_SEA, ELEMENTS, 12,
                "A slow orb of plasma that zaps everything near it, then explodes.", p -> {
                    Location at = Fx.eye(p).add(Fx.dir(p));
                    Vector v = Fx.dir(p).multiply(0.4);
                    boolean[] done = {false};
                    Fx.repeat(120, 1, i -> {
                        if (done[0]) return;
                        at.add(v);
                        for (int k = 0; k < 12; k++) {
                            Vector o = new Vector(Fx.rng().nextGaussian(), Fx.rng().nextGaussian(), Fx.rng().nextGaussian()).normalize().multiply(0.8);
                            Fx.dust(at.clone().add(o), k % 2 == 0 ? Color.fromRGB(200, 120, 255) : Color.fromRGB(120, 230, 255), 1.3f, 1, 0);
                        }
                        if (i % 8 == 0) {
                            for (LivingEntity e : Fx.nearby(at, 6, p)) {
                                if (!enemy(e, p)) continue;
                                Vector step = e.getEyeLocation().toVector().subtract(at.toVector()).multiply(1 / 8.0);
                                Location z = at.clone();
                                for (int s = 0; s < 8; s++) at.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, z.add(step), 2, 0.05, 0.05, 0.05, 0);
                                Fx.damage(e, 5, p);
                            }
                            Fx.sound(at, Sound.ENTITY_BEE_HURT, 1f, 0.5f);
                        }
                        if (i == 119 || at.getBlock().getType().isSolid()) {
                            Fx.explode(at, 3f, false, p);
                            done[0] = true;
                        }
                    });
                    return true;
                }));

        r.add(Power.active("acid_rain", "Acid Rain", Material.SLIME_BALL, ELEMENTS, 20,
                "A toxic cloud pours burning acid on an area for 8 seconds.", p -> {
                    Location c = Fx.targetLoc(p, 100);
                    Fx.repeat(80, 2, i -> {
                        Fx.dust(c.clone().add(0, 10, 0), Color.fromRGB(90, 110, 70), 3f, 20, 6);
                        Fx.dust(c.clone().add(0, 5, 0), Color.fromRGB(140, 255, 60), 0.8f, 30, 6);
                        if (i % 10 == 0) for (LivingEntity e : Fx.nearby(c, 9, p)) {
                            if (!enemy(e, p)) continue;
                            Fx.quietEffect(e, PotionEffectType.POISON, 60, 1);
                            Fx.quietEffect(e, PotionEffectType.WEAKNESS, 60, 1);
                            Fx.damage(e, 1.5, p);
                        }
                    });
                    return true;
                }));

        r.add(Power.active("absolute_zero", "Absolute Zero", Material.SNOW_BLOCK, ELEMENTS, 35,
                "Drop to absolute zero: everything within 15 blocks freezes solid for 6 seconds.", p -> {
                    Location c = p.getLocation();
                    c.getWorld().spawnParticle(Particle.SNOWFLAKE, c, 500, 8, 3, 8, 0.1);
                    Fx.sound(c, Sound.ENTITY_PLAYER_HURT_FREEZE, 3f, 0.5f);
                    for (LivingEntity e : Fx.nearby(c, 15, p)) {
                        if (!enemy(e, p)) continue;
                        e.setFreezeTicks(e.getMaxFreezeTicks() + 120);
                        Fx.effect(e, PotionEffectType.SLOWNESS, 120, 10);
                        if (e instanceof Mob m && !(e instanceof org.bukkit.entity.Boss)) {
                            m.setAI(false);
                            Fx.later(120, () -> { if (m.isValid()) m.setAI(true); });
                        }
                        for (Block b : Fx.sphere(e.getLocation().add(0, 1, 0), 2, true)) if (b.getType().isAir()) temp().set(b, Material.ICE, 6);
                    }
                    for (Block b : Fx.surface(c, 15)) {
                        if (b.getType() == Material.WATER) temp().set(b, Material.ICE, 30);
                        else if (b.getType().isSolid() && Fx.breakable(b) && b.getRelative(BlockFace.UP).getType().isAir()) temp().set(b, Material.SNOW_BLOCK, 30);
                    }
                    return true;
                }));
    }
}
