package me.omnipotence.power;

import me.omnipotence.Fx;
import me.omnipotence.OmnipotencePlugin;
import me.omnipotence.TempBlocks;
import me.omnipotence.Text;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.entity.Breeze;
import org.bukkit.entity.Evoker;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.Hoglin;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.PiglinBrute;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowman;
import org.bukkit.entity.Zombie;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;

import static me.omnipotence.power.FormPowers.attr;
import static me.omnipotence.power.FormPowers.unattr;
import static me.omnipotence.power.Spells.FIRE;
import static me.omnipotence.power.Spells.FROST;
import static me.omnipotence.power.Spells.LIGHT;
import static me.omnipotence.power.Spells.STORM;
import static me.omnipotence.power.Spells.VOID;

/** More powers for every original category, plus three new Forms. */
final class ExpansionPowers {

    private ExpansionPowers() {}

    private static TempBlocks temp() {
        return OmnipotencePlugin.get().tempBlocks();
    }

    private static void heal(LivingEntity e, double amt) {
        if (e instanceof Player pl && OmnipotencePlugin.get().powers().isWounded(pl)) return;
        AttributeInstance max = e.getAttribute(Attribute.MAX_HEALTH);
        e.setHealth(Math.min(max == null ? 20 : max.getValue(), e.getHealth() + amt));
    }

    static void register(PowerRegistry r) {
        forms(r);
        destruction(r);
        elements(r);
        telekinesis(r);
        movement(r);
        summons(r);
        reality(r);
        mind(r);
        divine(r);
    }

    // ---------------------------------------------------------------- FORMS
    private static void forms(PowerRegistry r) {
        r.add(Power.form("dragon_form", "Dragon Form", Material.DRAGON_HEAD,
                "Become part dragon: bigger, stronger, and you breathe fire whenever you sneak.")
                .enable(p -> { attr(p, Attribute.SCALE, "omni_dragon", 0.6); attr(p, Attribute.ATTACK_DAMAGE, "omni_dragon", 8); })
                .disable(p -> { unattr(p, Attribute.SCALE, "omni_dragon"); unattr(p, Attribute.ATTACK_DAMAGE, "omni_dragon"); })
                .tick(2, (p, t) -> {
                    p.getWorld().spawnParticle(Particle.SMALL_FLAME, p.getLocation().add(0, 1.6, 0), 2, 0.3, 0.3, 0.3, 0.01);
                    if (!p.isSneaking()) return;
                    Location eye = Fx.eye(p);
                    Vector d = Fx.dir(p);
                    for (int k = 1; k <= 10; k++) {
                        Location l = eye.clone().add(d.clone().multiply(k));
                        l.getWorld().spawnParticle(k > 7 ? Particle.SOUL_FIRE_FLAME : Particle.FLAME, l, 3, k * 0.08, k * 0.08, k * 0.08, 0.02);
                    }
                    if (t % 6 == 0) for (LivingEntity e : Spells.enemiesNear(p, eye, 11)) {
                        Vector to = e.getEyeLocation().toVector().subtract(eye.toVector());
                        if (to.length() < 11 && to.normalize().angle(d) < 0.4) { e.setFireTicks(80); Fx.damage(e, 3, p); }
                    }
                    if (t % 10 == 0) Fx.sound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_SHOOT, 0.6f, 1.2f);
                }));

        r.add(Power.form("lich_form", "Lich Form", Material.SKELETON_SKULL,
                "Become an undead sorcerer: the undead won't attack you, and your presence withers the living.")
                .tick(10, (p, t) -> {
                    p.getWorld().spawnParticle(Particle.SOUL, p.getLocation().add(0, 1, 0), 4, 0.4, 0.8, 0.4, 0.01);
                    if (t % 40 == 0) for (LivingEntity e : Spells.enemiesNear(p, p.getLocation(), 8)) Fx.quietEffect(e, PotionEffectType.WITHER, 60, 0);
                    for (org.bukkit.entity.Entity e : p.getNearbyEntities(16, 8, 16)) {
                        if (e instanceof Mob m && m.getTarget() != null && m.getTarget().equals(p)
                                && (e instanceof Zombie || e instanceof org.bukkit.entity.AbstractSkeleton || e instanceof org.bukkit.entity.Phantom)) m.setTarget(null);
                    }
                }));

        r.add(Power.form("cosmic_form", "Cosmic Form", Material.END_CRYSTAL,
                "Become made of starlight: you float lightly, fall slowly and glitter with stars.")
                .enable(p -> { attr(p, Attribute.GRAVITY, "omni_cosmic", -0.05); attr(p, Attribute.SAFE_FALL_DISTANCE, "omni_cosmic", 100); })
                .disable(p -> { unattr(p, Attribute.GRAVITY, "omni_cosmic"); unattr(p, Attribute.SAFE_FALL_DISTANCE, "omni_cosmic"); })
                .tick(3, (p, t) -> Fx.dust(p.getLocation().add(0, 1, 0), Fx.rainbow(t / 40.0), 1.2f, 3, 0.5)));
    }

    // ---------------------------------------------------------------- DESTRUCTION
    private static void destruction(PowerRegistry r) {
        var C = Power.Category.DESTRUCTION;

        r.add(Power.active("omega_cannon", "Omega Cannon", Material.CONDUIT, C, 60,
                "Charge for 2 seconds, then fire a beam so wide it erases everything for 150 blocks.", p -> {
                    Fx.sound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 4f, 0.5f);
                    Fx.repeat(40, 1, i -> {
                        Location h = Fx.eye(p).add(Fx.dir(p).multiply(1.5));
                        for (int k = 0; k < 8; k++) {
                            Vector o = new Vector(Fx.rng().nextGaussian(), Fx.rng().nextGaussian(), Fx.rng().nextGaussian()).normalize().multiply(3 - i * 0.07);
                            Fx.dust(h.clone().add(o), Fx.rainbow(i / 40.0 + k / 8.0), 1.5f, 1, 0);
                        }
                    });
                    Fx.later(40, () -> {
                        Location start = Fx.eye(p);
                        Vector d = Fx.dir(p);
                        Fx.sound(start, Sound.ENTITY_WARDEN_SONIC_BOOM, 5f, 0.4f);
                        Fx.repeat(15, 1, i -> {
                            for (int s = 0; s < 10; s++) {
                                Location l = start.clone().add(d.clone().multiply(i * 10 + s + 2));
                                Fx.dust(l, Fx.rainbow((i * 10 + s) / 30.0), 5f, 14, 2.5);
                                if (s % 5 == 0) Fx.explode(l, 7f, false, p);
                                for (LivingEntity e : Fx.nearby(l, 6, p)) Fx.damage(e, 40, p);
                            }
                        });
                    });
                    return true;
                }));

        r.add(Power.active("cluster_bomb", "Cluster Bomb", Material.FIREWORK_STAR, C, 15,
                "A bomb that bursts into eight smaller bombs.", p -> {
                    Location t = Fx.targetLoc(p, 80);
                    Spells.bolt(p, FIRE, 1.4, 80, 1, 6, 3f);
                    Fx.later((long) (Fx.eye(p).distance(t) / 1.4) + 2, () -> {
                        for (int k = 0; k < 8; k++) {
                            Location l = Fx.ground(Fx.randomAround(t, 7));
                            Fx.later(5 + k * 3L, () -> Fx.explode(l, 3f, false, p));
                        }
                    });
                    return true;
                }));

        r.add(Power.active("carpet_bomb", "Carpet Bombing", Material.TNT, C, 30,
                "A line of explosions marches 60 blocks forward from you.", p -> {
                    Vector d = p.getLocation().getDirection().setY(0);
                    if (d.lengthSquared() < 0.01) return false;
                    d.normalize();
                    Location s = p.getLocation();
                    final Vector dir = d;
                    Fx.repeat(20, 2, i -> {
                        Location l = Fx.ground(s.clone().add(dir.clone().multiply(5 + i * 3)));
                        Fx.explode(l, 4f, false, p);
                        Fx.explode(Fx.ground(l.clone().add(new Vector(-dir.getZ(), 0, dir.getX()).multiply(4))), 3f, false, p);
                        Fx.explode(Fx.ground(l.clone().add(new Vector(dir.getZ(), 0, -dir.getX()).multiply(4))), 3f, false, p);
                    });
                    return true;
                }));

        r.add(Power.active("ground_zero", "Ground Zero", Material.RESPAWN_ANCHOR, C, 40,
                "Rings of explosions collapse inward onto your target.", p -> {
                    Location t = Fx.ground(Fx.targetLoc(p, 120));
                    Fx.repeat(6, 5, i -> {
                        double rad = 18 - i * 3;
                        int n = (int) Math.max(1, rad / 1.5);
                        for (int k = 0; k < n; k++) {
                            double a = Math.PI * 2 * k / n;
                            Fx.explode(Fx.ground(t.clone().add(Math.cos(a) * rad, 0, Math.sin(a) * rad)), 3f, false, p);
                        }
                        if (i == 5) Fx.explode(t, 10f, true, p);
                    });
                    return true;
                }));

        r.add(Power.active("napalm", "Napalm Strike", Material.LAVA_BUCKET, C, 25,
                "Paint a 40-block line of fire across the ground.", p -> {
                    Vector d = p.getLocation().getDirection().setY(0);
                    if (d.lengthSquared() < 0.01) return false;
                    d.normalize();
                    Location s = p.getLocation();
                    final Vector dir = d;
                    Fx.repeat(40, 1, i -> {
                        Location c = Fx.ground(s.clone().add(dir.clone().multiply(3 + i)));
                        for (int w = -2; w <= 2; w++) {
                            Block b = c.clone().add(new Vector(-dir.getZ(), 0, dir.getX()).multiply(w)).getBlock();
                            if (b.getType().isAir() && b.getRelative(0, -1, 0).getType().isSolid()) temp().set(b, Material.FIRE, 12);
                        }
                        c.getWorld().spawnParticle(Particle.FLAME, c, 20, 2, 0.5, 2, 0.05);
                        for (LivingEntity e : Spells.enemiesNear(p, c, 3)) { e.setFireTicks(200); Fx.damage(e, 3, p); }
                    });
                    return true;
                }));

        r.add(Power.active("shrapnel_nova", "Shrapnel Nova", Material.IRON_NUGGET, C, 12,
                "Explode a ring of razor shrapnel outward from you.", p -> Spells.nova(p, p.getLocation(), Spells.STEEL, 16, 12, 1.5)));

        r.add(Power.active("demolish", "Demolish", Material.IRON_PICKAXE, C, 15,
                "Erase a giant cube of the world where you look.", p -> {
                    if (!Fx.destructionAllowed()) return false;
                    Block t = Fx.targetBlock(p, 100);
                    if (t == null) return false;
                    Fx.repeat(13, 1, y -> {
                        for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) {
                            Block b = t.getRelative(x, 6 - y, z);
                            if (!Fx.breakable(b)) continue;
                            if (Fx.rng().nextInt(25) == 0) b.getWorld().spawnParticle(Particle.BLOCK, b.getLocation().add(0.5, 0.5, 0.5), 4, 0.3, 0.3, 0.3, 0, b.getBlockData());
                            b.setType(Material.AIR, false);
                        }
                        Fx.sound(t.getLocation(), Sound.BLOCK_STONE_BREAK, 2f, 0.5f);
                    });
                    return true;
                }));
    }

    // ---------------------------------------------------------------- ELEMENTS
    private static void elements(PowerRegistry r) {
        var C = Power.Category.ELEMENTS;

        r.add(Power.active("fire_tornado", "Fire Tornado", Material.BLAZE_ROD, C, 25,
                "A towering tornado of flame that burns and lifts everything.", p -> {
                    Location base = Fx.ground(Fx.targetLoc(p, 80));
                    Fx.repeat(120, 1, i -> {
                        for (int y = 0; y < 22; y += 2) {
                            double rad = 0.6 + y * 0.35, a = i * 0.5 + y;
                            base.getWorld().spawnParticle(y % 4 == 0 ? Particle.FLAME : Particle.SOUL_FIRE_FLAME,
                                    base.clone().add(Math.cos(a) * rad, y, Math.sin(a) * rad), 2, 0.1, 0.1, 0.1, 0.01);
                        }
                        for (LivingEntity e : Spells.enemiesNear(p, base, 8)) {
                            Fx.pull(e, base.clone().add(0, 4, 0), 0.4);
                            e.setFireTicks(80);
                            if (i % 20 == 0) Fx.damage(e, 3, p);
                        }
                    });
                    return true;
                }));

        r.add(Power.active("ice_comet", "Ice Comet", Material.BLUE_ICE, C, 8,
                "A comet of ice that shatters into a freezing explosion.", p -> Spells.bolt(p, FROST, 1.6, 80, 1, 12, 3f)));

        r.add(Power.active("lightning_spear", "Lightning Spear", Material.TRIDENT, C, 6,
                "Throw a spear of pure lightning.", p -> Spells.ray(p, STORM, 70, 1.4, 14)));

        r.add(Power.active("frost_nova", "Frost Nova", Material.SNOW_BLOCK, C, 12,
                "A blast of cold that freezes everything around you.", p -> Spells.nova(p, p.getLocation(), FROST, 14, 8, 0.8)));

        r.add(Power.active("magma_wave", "Magma Wave", Material.MAGMA_BLOCK, C, 12,
                "A burning wave of magma rolls over your enemies.", p -> Spells.wave(p, FIRE, 30, 7, 10, 1.2)));

        r.add(Power.active("storm_cloud", "Storm Cloud", Material.GRAY_WOOL, C, 25,
                "A thundercloud parks over your target and strikes anything under it.", p -> {
                    Location c = Fx.targetLoc(p, 80);
                    Fx.repeat(40, 5, i -> {
                        Fx.dust(c.clone().add(0, 12, 0), Color.fromRGB(90, 90, 100), 4f, 40, 6);
                        if (i % 2 == 0) {
                            List<LivingEntity> list = Spells.enemiesNear(p, c, 9);
                            Fx.lightning(list.isEmpty() ? Fx.ground(Fx.randomAround(c, 8)) : list.get(Fx.rng().nextInt(list.size())).getLocation(), p);
                        }
                    });
                    return true;
                }));

        r.add(Power.active("mass_freeze", "Mass Freeze", Material.ICE, C, 30,
                "Encase every enemy within 12 blocks in ice.", p -> {
                    List<LivingEntity> list = Spells.enemiesNear(p, p.getLocation(), 12);
                    for (LivingEntity e : list) {
                        for (Block b : Fx.sphere(e.getLocation().add(0, 1, 0), 2, true)) if (b.getType().isAir()) temp().set(b, Material.ICE, 8);
                        FROST.onHit().accept(e, p);
                    }
                    return !list.isEmpty();
                }));

        r.add(Power.active("steam_burst", "Steam Burst", Material.WATER_BUCKET, C, 10,
                "Superheated steam scalds everything near you.", p -> {
                    p.getWorld().spawnParticle(Particle.CLOUD, p.getLocation().add(0, 1, 0), 200, 4, 1.5, 4, 0.1);
                    Fx.sound(p.getLocation(), Sound.BLOCK_FIRE_EXTINGUISH, 3f, 0.6f);
                    for (LivingEntity e : Spells.enemiesNear(p, p.getLocation(), 9)) { Fx.damage(e, 9, p); Fx.effect(e, PotionEffectType.BLINDNESS, 40, 0); }
                    return true;
                }));
    }

    // ---------------------------------------------------------------- TELEKINESIS
    private static void telekinesis(PowerRegistry r) {
        var C = Power.Category.TELEKINESIS;

        r.add(Power.active("boulder_toss", "Boulder Toss", Material.COBBLESTONE, C, 5,
                "Rip a boulder out of the ground and throw it immediately.", p -> {
                    if (!Fx.destructionAllowed()) return false;
                    List<FallingBlock> rocks = new ArrayList<>();
                    Location from = p.getEyeLocation().add(Fx.dir(p).multiply(2)).add(0, 1, 0);
                    for (Block b : Fx.sphere(p.getLocation().subtract(0, 2, 0), 2, false)) {
                        if (!Fx.breakable(b) || !b.getType().isSolid() || rocks.size() > 20) continue;
                        Material m = b.getType();
                        b.setType(Material.AIR, false);
                        FallingBlock fb = p.getWorld().spawnFallingBlock(from.clone().add(Fx.rng().nextDouble(-1, 1), Fx.rng().nextDouble(-1, 1), Fx.rng().nextDouble(-1, 1)), m.createBlockData());
                        fb.setDropItem(false);
                        fb.setHurtEntities(true);
                        rocks.add(fb);
                    }
                    if (rocks.isEmpty()) return false;
                    Vector v = Fx.dir(p).multiply(2.4);
                    for (int i = 0; i < rocks.size(); i++) {
                        FallingBlock fb = rocks.get(i);
                        fb.setVelocity(v);
                        me.omnipotence.Keys.tag(fb, OmnipotencePlugin.get().keys().thrown, p.getUniqueId().toString());
                        if (i % 6 == 0) me.omnipotence.Keys.tag(fb, OmnipotencePlugin.get().keys().boom, p.getUniqueId().toString());
                    }
                    Fx.sound(p.getLocation(), Sound.ENTITY_IRON_GOLEM_ATTACK, 2f, 0.5f);
                    return true;
                }));

        r.add(Power.active("mass_grab", "Mass Lift", Material.ENDER_EYE, C, 18,
                "Lift every enemy near you into the air, hold them there, then slam them down.", p -> {
                    List<LivingEntity> list = Spells.enemiesNear(p, p.getLocation(), 14);
                    if (list.isEmpty()) return false;
                    List<Location> holds = new ArrayList<>();
                    for (LivingEntity e : list) holds.add(e.getLocation().add(0, 6, 0));
                    Fx.repeat(51, 1, i -> {
                        for (int k = 0; k < list.size(); k++) {
                            LivingEntity e = list.get(k);
                            if (!e.isValid()) continue;
                            if (i == 50) { e.setVelocity(new Vector(0, -4, 0)); Fx.later(6, () -> Fx.damage(e, 14, p)); continue; }
                            Location h = holds.get(k).clone();
                            h.setDirection(e.getLocation().getDirection());
                            e.teleport(e.getLocation().add(h.toVector().subtract(e.getLocation().toVector()).multiply(0.2)));
                            e.setFallDistance(0);
                            Spells.puff(e.getLocation(), VOID, 0.5, 1f, 2, 0.3);
                        }
                    });
                    return true;
                }));

        r.add(Power.active("gravity_crush", "Gravity Crush", Material.ANVIL, C, 15,
                "Multiply gravity on everything near you: they are pinned and crushed.", p -> {
                    List<LivingEntity> list = Spells.enemiesNear(p, p.getLocation(), 12);
                    for (LivingEntity e : list) {
                        ControlPowers.tempAttr(e, Attribute.GRAVITY, "omni_crush", 0.3, 5);
                        ControlPowers.tempAttr(e, Attribute.JUMP_STRENGTH, "omni_crush", -10, 5);
                        e.setVelocity(new Vector(0, -3, 0));
                        Fx.repeat(5, 20, i -> { if (e.isValid()) Fx.damage(e, 3, p); });
                    }
                    Fx.sound(p.getLocation(), Sound.BLOCK_ANVIL_LAND, 2f, 0.3f);
                    return !list.isEmpty();
                }));

        r.add(Power.active("debris_shield", "Debris Shield", Material.POLISHED_ANDESITE, C, 25,
                "A shell of spinning rocks blocks arrows and smashes anyone who gets close (10s).", p -> {
                    Fx.repeat(100, 2, i -> {
                        Location c = p.getLocation().add(0, 1, 0);
                        for (int k = 0; k < 12; k++) {
                            double a = i * 0.3 + k * Math.PI / 6, y = Math.sin(i * 0.1 + k) * 1.2;
                            c.getWorld().spawnParticle(Particle.BLOCK, c.clone().add(Math.cos(a) * 2.2, y, Math.sin(a) * 2.2), 2, 0.05, 0.05, 0.05, 0, Material.STONE.createBlockData());
                        }
                        for (org.bukkit.entity.Entity e : p.getNearbyEntities(3, 3, 3)) {
                            if (e instanceof org.bukkit.entity.Projectile pr && !p.equals(pr.getShooter())) e.remove();
                            else if (e instanceof LivingEntity le && Spells.enemy(le, p) && i % 5 == 0) { Fx.damage(le, 4, p); Fx.knock(le, p.getLocation(), 1.2, 0.4); }
                        }
                    });
                    return true;
                }));

        r.add(Power.active("sky_stone", "Sky Stone", Material.DEEPSLATE, C, 20,
                "Summon a giant block of stone in the sky and drop it on your target.", p -> {
                    Location t = Fx.ground(Fx.targetLoc(p, 100));
                    for (int x = -1; x <= 1; x++) for (int y = 0; y <= 2; y++) for (int z = -1; z <= 1; z++) {
                        FallingBlock fb = ArsenalPowers.vanishingBlock(t.clone().add(x, 25 + y, z), Material.DEEPSLATE, p);
                        fb.setVelocity(new Vector(0, -1.6, 0));
                    }
                    Fx.later(18, () -> { Fx.explode(t, 5f, false, p); for (LivingEntity e : Spells.enemiesNear(p, t, 4)) Fx.damage(e, 20, p); });
                    return true;
                }));
    }

    // ---------------------------------------------------------------- MOVEMENT
    private static void movement(PowerRegistry r) {
        var C = Power.Category.MOVEMENT;

        r.add(Power.active("grapple", "Grapple", Material.FISHING_ROD, C, 2,
                "Fire a grappling line and pull yourself to where you look.", p -> {
                    Block b = Fx.targetBlock(p, 60);
                    if (b == null) return false;
                    Location to = b.getLocation().add(0.5, 1, 0.5);
                    Vector v = to.toVector().subtract(p.getLocation().toVector());
                    p.setVelocity(v.normalize().multiply(Math.min(4, v.length() / 4)).setY(Math.min(2, v.getY() / 6 + 0.6)));
                    Vector st = to.toVector().subtract(Fx.eye(p).toVector()).multiply(1 / 30.0);
                    Location l = Fx.eye(p);
                    for (int i = 0; i < 30; i++) Fx.dust(l.add(st), Color.fromRGB(200, 200, 200), 0.6f, 1, 0);
                    Fx.sound(p.getLocation(), Sound.ENTITY_FISHING_BOBBER_THROW, 2f, 0.6f);
                    return true;
                }));

        r.add(Power.active("blast_dash", "Blast Dash", Material.TNT_MINECART, C, 5,
                "Dash forward, leaving a trail of explosions behind you.", p -> {
                    Vector d = Fx.dir(p).setY(0.15).normalize();
                    Fx.repeat(8, 2, i -> {
                        Location behind = p.getLocation();
                        p.setVelocity(d.clone().multiply(2.4));
                        Fx.later(4, () -> Fx.explode(behind, 2.5f, false, p));
                    });
                    return true;
                }));

        r.add(Power.active("sky_walk", "Sky Walk", Material.GLASS, C, 20,
                "For 15 seconds, glowing platforms appear under your feet wherever you walk.", p -> {
                    Fx.repeat(150, 2, i -> {
                        if (p.isSneaking()) return;
                        Block under = p.getLocation().subtract(0, 1, 0).getBlock();
                        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                            Block b = under.getRelative(x, 0, z);
                            if (b.getType().isAir()) temp().set(b, Material.LIGHT_BLUE_STAINED_GLASS, 3);
                        }
                    });
                    Text.actionBar(p, "<aqua>Sky Walk: walk on air for 15 seconds (sneak to drop).");
                    return true;
                }));

        r.add(Power.active("recall_home", "Recall Home", Material.RED_BED, C, 60,
                "Teleport to your bed (or the world spawn).", p -> {
                    Location home = p.getRespawnLocation();
                    if (home == null) home = p.getWorld().getSpawnLocation();
                    Spells.burst(p.getLocation().add(0, 1, 0), VOID, 2);
                    p.teleport(home);
                    Spells.burst(home.clone().add(0, 1, 0), VOID, 2);
                    Fx.sound(home, Sound.BLOCK_PORTAL_TRAVEL, 0.5f, 1.6f);
                    return true;
                }));

        r.add(Power.active("overdrive", "Overdrive", Material.GOLDEN_BOOTS, C, 30,
                "Ten seconds of extreme speed and huge jumps.", p -> {
                    Fx.effect(p, PotionEffectType.SPEED, 200, 5);
                    Fx.effect(p, PotionEffectType.JUMP_BOOST, 200, 3);
                    Fx.repeat(100, 2, i -> Fx.dust(p.getLocation().add(0, 0.5, 0), Color.fromRGB(255, 210, 60), 1.4f, 3, 0.3));
                    return true;
                }));

        r.add(Power.active("star_jump", "Star Jump", Material.NETHER_STAR, C, 6,
                "Leap 50 blocks into the sky and float gently back down.", p -> {
                    p.setVelocity(new Vector(0, 4.5, 0).add(Fx.dir(p).setY(0).multiply(0.8)));
                    Fx.later(20, () -> Fx.effect(p, PotionEffectType.SLOW_FALLING, 200, 0));
                    Fx.repeat(20, 1, i -> Fx.dust(p.getLocation(), Fx.rainbow(i / 20.0), 1.8f, 4, 0.3));
                    return true;
                }));
    }

    // ---------------------------------------------------------------- SUMMONS
    private static void summons(PowerRegistry r) {
        var C = Power.Category.SUMMONS;

        r.add(Power.active("breeze_squad", "Breeze Squad", Material.BREEZE_ROD, C, 30,
                "Four Breezes blast your enemies with wind charges.", p -> {
                    for (int i = 0; i < 4; i++) SummonPowers.minion(Breeze.class, Fx.ground(Fx.randomAround(p.getLocation(), 4)), p, 45, null);
                    return true;
                }));

        r.add(Power.active("evoker_coven", "Evoker Coven", Material.TOTEM_OF_UNDYING, C, 45,
                "Three Evokers summon fangs and vexes against your enemies.", p -> {
                    for (int i = 0; i < 3; i++) SummonPowers.minion(Evoker.class, Fx.ground(Fx.randomAround(p.getLocation(), 4)), p, 45, null);
                    return true;
                }));

        r.add(Power.active("zombie_horde", "Zombie Horde", Material.ZOMBIE_HEAD, C, 40,
                "Fifteen zombies flood toward your target.", p -> {
                    Location t = Fx.targetLoc(p, 40);
                    for (int i = 0; i < 15; i++)
                        SummonPowers.minion(Zombie.class, Fx.ground(Fx.randomAround(t, 7)), p, 45, z -> { z.setShouldBurnInDay(false); z.setAdult(); });
                    return true;
                }));

        r.add(Power.active("piglin_brutes", "Piglin Brutes", Material.GOLDEN_AXE, C, 35,
                "Four axe-wielding Piglin Brutes charge in.", p -> {
                    for (int i = 0; i < 4; i++) SummonPowers.minion(PiglinBrute.class, Fx.ground(Fx.randomAround(p.getLocation(), 4)), p, 45, b -> {
                        b.setImmuneToZombification(true);
                        b.getEquipment().setItemInMainHand(new ItemStack(Material.GOLDEN_AXE));
                    });
                    return true;
                }));

        r.add(Power.active("hoglin_stampede", "Hoglin Stampede", Material.CRIMSON_FUNGUS, C, 35,
                "Four Hoglins rampage through your enemies.", p -> {
                    for (int i = 0; i < 4; i++) SummonPowers.minion(Hoglin.class, Fx.ground(Fx.randomAround(p.getLocation(), 4)), p, 45, h -> h.setImmuneToZombification(true));
                    return true;
                }));

        r.add(Power.active("snow_army", "Snow Army", Material.CARVED_PUMPKIN, C, 25,
                "Eight snow golems pelt your enemies with snowballs.", p -> {
                    for (int i = 0; i < 8; i++) SummonPowers.minion(Snowman.class, Fx.ground(Fx.randomAround(p.getLocation(), 5)), p, 60, null);
                    return true;
                }));
    }

    // ---------------------------------------------------------------- REALITY
    private static void reality(PowerRegistry r) {
        var C = Power.Category.REALITY;

        r.add(Power.active("time_accelerate", "Time Acceleration", Material.CLOCK, C, 30,
                "Fast-forward time: a whole day passes in 10 seconds.", p -> {
                    var w = p.getWorld();
                    Fx.repeat(100, 2, i -> w.setTime(w.getTime() + 480));
                    Text.broadcast("<green>⏩ The Omnipotent fast-forwards time.");
                    return true;
                }));

        r.add(Power.active("quicksand", "Quicksand", Material.SOUL_SAND, C, 15,
                "Turn the ground under your target into sucking quicksand for 12 seconds.", p -> {
                    Location c = Fx.ground(Fx.targetLoc(p, 60));
                    for (Block b : Fx.surface(c, 6)) if (Fx.breakable(b) && b.getType().isSolid()) {
                        temp().set(b, Material.SOUL_SAND, 12);
                        Block below = b.getRelative(0, -1, 0);
                        if (Fx.breakable(below)) temp().set(below, Material.POWDER_SNOW, 12);
                    }
                    Fx.repeat(60, 4, i -> { for (LivingEntity e : Spells.enemiesNear(p, c, 6)) e.setVelocity(e.getVelocity().setY(-0.3)); });
                    return true;
                }));

        r.add(Power.active("arena_walls", "Arena", Material.STONE_BRICKS, C, 30,
                "Raise a giant circular arena wall around your target so nobody can escape (30s).", p -> {
                    Location c = Fx.ground(Fx.targetLoc(p, 60));
                    Fx.repeat(8, 2, y -> {
                        for (int k = 0; k < 120; k++) {
                            double a = Math.PI * 2 * k / 120;
                            Block b = c.clone().add(Math.cos(a) * 16, y - 1, Math.sin(a) * 16).getBlock();
                            if (b.getType().isAir() || b.isReplaceable()) temp().set(b, y == 7 ? Material.CHISELED_STONE_BRICKS : Material.STONE_BRICKS, 30);
                        }
                        Fx.sound(c, Sound.BLOCK_STONE_PLACE, 2f, 0.5f);
                    });
                    return true;
                }));

        r.add(Power.active("lava_moat", "Lava Moat", Material.LAVA_BUCKET, C, 30,
                "Surround yourself with a ring of lava for 15 seconds.", p -> {
                    Location c = p.getLocation();
                    for (int k = 0; k < 90; k++) {
                        double a = Math.PI * 2 * k / 90;
                        Block b = Fx.ground(c.clone().add(Math.cos(a) * 7, 0, Math.sin(a) * 7)).subtract(0, 1, 0).getBlock();
                        if (Fx.breakable(b)) temp().set(b, Material.LAVA, 15);
                    }
                    return true;
                }));

        r.add(Power.active("glacier", "Glacier", Material.PACKED_ICE, C, 30,
                "A mountain of ice erupts out of the ground (melts after a minute).", p -> {
                    Location base = Fx.ground(Fx.targetLoc(p, 80)).subtract(0, 1, 0);
                    Fx.repeat(14, 1, y -> {
                        int rad = 9 - y * 9 / 14;
                        for (int x = -rad; x <= rad; x++) for (int z = -rad; z <= rad; z++) {
                            if (x * x + z * z > rad * rad + Fx.rng().nextInt(3)) continue;
                            Block b = base.clone().add(x, y, z).getBlock();
                            if (b.getType().isAir() || b.isReplaceable()) temp().set(b, Fx.rng().nextInt(4) == 0 ? Material.BLUE_ICE : Material.PACKED_ICE, 60);
                        }
                        for (LivingEntity e : Spells.enemiesNear(p, base.clone().add(0, y, 0), 9)) e.setVelocity(new Vector(0, 0.6, 0));
                    });
                    return true;
                }));

        r.add(Power.active("cave_in", "Cave-In", Material.GRAVEL, C, 15,
                "The sky above your enemies collapses in a rain of rock.", p -> {
                    Location c = Fx.targetLoc(p, 60);
                    List<LivingEntity> list = Spells.enemiesNear(p, c, 12);
                    Fx.repeat(30, 2, i -> {
                        Location at = (list.isEmpty() ? Fx.randomAround(c, 8) : list.get(i % list.size()).getLocation()).clone().add(Fx.rng().nextDouble(-2, 2), 12, Fx.rng().nextDouble(-2, 2));
                        ArsenalPowers.vanishingBlock(at, Fx.rng().nextBoolean() ? Material.COBBLESTONE : Material.GRAVEL, p);
                    });
                    return true;
                }));
    }

    // ---------------------------------------------------------------- MIND
    private static void mind(PowerRegistry r) {
        var C = Power.Category.MIND;

        r.add(Power.active("berserk", "Berserk", Material.REDSTONE, C, 15,
                "Drive a mob insane: it attacks the creatures around it instead of you.", p -> Spells.curse(p, Spells.BLOOD, 50, 2, (e, pl) -> {
                    if (!(e instanceof Mob m)) return;
                    LivingEntity t = ArsenalPowers.nearestEnemy(m.getLocation(), pl, 20, java.util.Set.of(m));
                    if (t != null && !t.equals(pl)) m.setTarget(t);
                    Fx.effect(m, PotionEffectType.STRENGTH, 400, 2);
                    Fx.effect(m, PotionEffectType.SPEED, 400, 1);
                })));

        r.add(Power.active("mind_blast", "Mind Blast", Material.AMETHYST_CLUSTER, C, 8,
                "A psychic blast that hurls a creature away and scrambles its senses.", p -> Spells.curse(p, Spells.ARCANE, 50, 12, (e, pl) -> {
                    Fx.knock(e, pl.getLocation(), 2.5, 0.8);
                    Fx.effect(e, PotionEffectType.NAUSEA, 120, 0);
                })));

        r.add(Power.active("psychic_scream", "Psychic Scream", Material.SCULK_SHRIEKER, C, 15,
                "A silent scream inside every mind near you.", p -> {
                    for (LivingEntity e : Spells.enemiesNear(p, p.getLocation(), 16)) { Fx.effect(e, PotionEffectType.NAUSEA, 160, 0); Fx.effect(e, PotionEffectType.DARKNESS, 100, 0); }
                    return Spells.nova(p, p.getLocation(), Spells.ARCANE, 16, 8, 0.8);
                }));

        r.add(Power.active("hypnosis", "Hypnosis", Material.SPYGLASS, C, 20,
                "Hypnotise a creature or player: it walks slowly toward you for 5 seconds, helpless.", p -> Spells.curse(p, Spells.ARCANE, 40, 0, (e, pl) -> {
                    if (e instanceof Player v) Text.title(v, "<light_purple>...", "<gray>you feel drawn toward " + Text.esc(pl.getName()), 0, 100, 10);
                    Fx.repeat(50, 2, i -> {
                        if (!e.isValid() || !pl.isOnline()) return;
                        Vector to = pl.getLocation().toVector().subtract(e.getLocation().toVector());
                        if (to.length() > 2) e.setVelocity(to.normalize().multiply(0.25).setY(e.getVelocity().getY()));
                        Location look = e.getLocation();
                        look.setDirection(to);
                        e.setRotation(look.getYaw(), look.getPitch());
                        Spells.puff(e.getEyeLocation().add(0, 0.6, 0), Spells.ARCANE, i / 50.0, 1f, 2, 0.2);
                    });
                })));

        r.add(Power.active("brainwash", "Brainwash", Material.WRITABLE_BOOK, C, 60,
                "Every monster within 30 blocks becomes your servant for 2 minutes.", p -> {
                    int n = 0;
                    for (LivingEntity e : Fx.nearby(p.getLocation(), 30, p)) {
                        if (!(e instanceof org.bukkit.entity.Monster m) || e instanceof org.bukkit.entity.Boss) continue;
                        me.omnipotence.Keys.tag(m, OmnipotencePlugin.get().keys().minion, p.getUniqueId().toString());
                        m.setTarget(SummonPowers.nearestEnemy(m, p, 30));
                        Spells.burst(m.getEyeLocation(), Spells.ARCANE, 1);
                        Fx.later(2400, () -> { if (m.isValid()) m.getPersistentDataContainer().remove(OmnipotencePlugin.get().keys().minion); });
                        n++;
                    }
                    return n > 0;
                }));

        r.add(Power.active("mass_confusion", "Mass Confusion", Material.SUSPICIOUS_STEW, C, 15,
                "Every mob near your target forgets who it was fighting and attacks a random neighbour.", p -> {
                    Location c = Fx.targetLoc(p, 60);
                    List<LivingEntity> list = new ArrayList<>(Fx.nearby(c, 14, p));
                    int n = 0;
                    for (LivingEntity e : list) {
                        if (!(e instanceof Mob m) || list.size() < 2) continue;
                        LivingEntity t = list.get(Fx.rng().nextInt(list.size()));
                        if (t != m) { m.setTarget(t); n++; }
                        Fx.effect(m, PotionEffectType.NAUSEA, 200, 0);
                    }
                    Spells.burst(c, Spells.CHAOS, 6);
                    return n > 0;
                }));
    }

    // ---------------------------------------------------------------- DIVINE
    private static void divine(PowerRegistry r) {
        var C = Power.Category.DIVINE;

        r.add(Power.active("sun_lance", "Sun Lance", Material.BLAZE_ROD, C, 8,
                "A lance of burning sunlight.", p -> Spells.ray(p, LIGHT, 80, 1.5, 16)));

        r.add(Power.active("smite_rain", "Heaven's Rain", Material.GLOWSTONE_DUST, C, 20,
                "Holy light rains on everything in a wide area.", p -> Spells.rain(p, Fx.targetLoc(p, 100), LIGHT, 16, 40, 6)));

        r.add(Power.active("resurrection_light", "Light of Renewal", Material.TOTEM_OF_UNDYING, C, 45,
                "Every player within 25 blocks is fully healed, cleansed and shielded.", p -> {
                    for (LivingEntity e : Fx.nearby(p.getLocation(), 25, null)) {
                        if (!(e instanceof Player pl)) continue;
                        heal(pl, 40);
                        for (var pe : new ArrayList<>(pl.getActivePotionEffects())) if (pe.getType().getCategory() == org.bukkit.potion.PotionEffectTypeCategory.HARMFUL) pl.removePotionEffect(pe.getType());
                        Fx.effect(pl, PotionEffectType.ABSORPTION, 1200, 3);
                        pl.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, pl.getLocation().add(0, 1, 0), 40, 0.4, 1, 0.4, 0.3);
                    }
                    Fx.sound(p.getLocation(), Sound.ITEM_TOTEM_USE, 1f, 1.2f);
                    return true;
                }));

        r.add(Power.active("seraph_wings", "Seraph Wings", Material.ELYTRA, C, 40,
                "Fly on burning wings for 15 seconds, dropping holy fire on everything below you.", p -> {
                    boolean had = p.getAllowFlight();
                    p.setAllowFlight(true);
                    p.setFlying(true);
                    p.setVelocity(new Vector(0, 1, 0));
                    Fx.repeat(150, 2, i -> {
                        if (!p.isOnline()) return;
                        for (int s = -1; s <= 1; s += 2) for (int k = 1; k <= 8; k++) {
                            Vector right = new Vector(-p.getLocation().getDirection().getZ(), 0, p.getLocation().getDirection().getX()).normalize();
                            Fx.dust(p.getLocation().add(0, 1.4 + Math.sin(k * 0.4) * 0.4, 0).add(right.multiply(s * k * 0.3)), Color.fromRGB(255, 230 - k * 10, 120), 1.2f, 1, 0);
                        }
                        if (i % 10 == 0) {
                            Location below = Fx.ground(p.getLocation());
                            Spells.burst(below, LIGHT, 2);
                            for (LivingEntity e : Spells.enemiesNear(p, below, 4)) Spells.hit(e, p, LIGHT, 5);
                        }
                        if (i == 149 && !had && !OmnipotencePlugin.get().powers().has(p, "flight")) { p.setFlying(false); p.setAllowFlight(false); }
                    });
                    return true;
                }));

        r.add(Power.active("holy_shield", "Holy Shield", Material.SHIELD, C, 30,
                "Every player near you gets 8 extra hearts of golden shielding.", p -> {
                    for (LivingEntity e : Fx.nearby(p.getLocation(), 20, null)) if (e instanceof Player) Fx.effect(e, PotionEffectType.ABSORPTION, 1200, 3);
                    Spells.nova(p, p.getLocation(), LIGHT, 20, 0, 0);
                    return true;
                }));

        r.add(Power.active("purification", "Purification", Material.WATER_BUCKET, C, 15,
                "A wave of holy light that burns monsters and cleanses friends.", p -> {
                    for (LivingEntity e : Fx.nearby(p.getLocation(), 16, null)) {
                        if (e instanceof org.bukkit.entity.Monster) { e.setFireTicks(200); Fx.damage(e, 10, p); }
                        else if (e instanceof Player pl) for (var pe : new ArrayList<>(pl.getActivePotionEffects()))
                            if (pe.getType().getCategory() == org.bukkit.potion.PotionEffectTypeCategory.HARMFUL) pl.removePotionEffect(pe.getType());
                    }
                    return Spells.nova(p, p.getLocation(), LIGHT, 16, 0, 0);
                }));

        r.add(Power.active("halo_strike", "Halo Strike", Material.GOLD_BLOCK, C, 10,
                "Throw your halo like a blazing disc. It cuts through everything and returns.", p -> {
                    WeaponPowers.throwWeapon(p, Material.GOLD_BLOCK, 1.6, 20, true, 12, 0.6f);
                    return true;
                }));
    }

    @SuppressWarnings("unused")
    private static Power.Category none() { return Power.Category.DIVINE; }
}
