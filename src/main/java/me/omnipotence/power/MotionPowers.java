package me.omnipotence.power;

import me.omnipotence.Fx;
import me.omnipotence.Keys;
import me.omnipotence.OmnipotencePlugin;
import me.omnipotence.Text;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.entity.Blaze;
import org.bukkit.entity.Enderman;
import org.bukkit.entity.Entity;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Ravager;
import org.bukkit.entity.Warden;
import org.bukkit.entity.Wither;
import org.bukkit.entity.Zombie;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static me.omnipotence.power.Power.Category.MOVEMENT;
import static me.omnipotence.power.Power.Category.SUMMONS;
import static me.omnipotence.power.Power.Category.TELEKINESIS;

/** More telekinesis, movement and summoning powers. */
final class MotionPowers {

    private MotionPowers() {}

    private static final Map<UUID, Location[]> PORTALS = new HashMap<>();

    private static boolean enemy(LivingEntity e, Player p) {
        return ArsenalPowers.enemy(e, p);
    }

    private static Location safeIn(World w, int x, int z) {
        if (w.getEnvironment() == World.Environment.NETHER) {
            for (int y = 32; y < 110; y++) {
                Block feet = w.getBlockAt(x, y, z);
                if (feet.getType().isAir() && feet.getRelative(0, 1, 0).getType().isAir()
                        && feet.getRelative(0, -1, 0).getType().isSolid()) return feet.getLocation().add(0.5, 0, 0.5);
            }
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                w.getBlockAt(x + dx, 63, z + dz).setType(Material.OBSIDIAN);
                for (int y = 64; y < 67; y++) w.getBlockAt(x + dx, y, z + dz).setType(Material.AIR);
            }
            return new Location(w, x + 0.5, 64, z + 0.5);
        }
        if (w.getEnvironment() == World.Environment.THE_END) {
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                w.getBlockAt(100 + dx, 48, dz).setType(Material.OBSIDIAN);
                for (int y = 49; y < 52; y++) w.getBlockAt(100 + dx, y, dz).setType(Material.AIR);
            }
            return new Location(w, 100.5, 49, 0.5);
        }
        return Fx.ground(new Location(w, x + 0.5, 64, z + 0.5));
    }

    static void register(PowerRegistry r) {

        // ---------------- TELEKINESIS ----------------

        r.add(Power.active("block_barrage", "Block Barrage", Material.DISPENSER, TELEKINESIS, 10,
                "Rip blocks out of the ground and machine-gun them at your target.", p -> {
                    if (!Fx.destructionAllowed()) return false;
                    Fx.repeat(40, 2, i -> {
                        Block top = p.getWorld().getHighestBlockAt(Fx.randomAround(p.getLocation(), 6));
                        if (!Fx.breakable(top) || !top.getType().isSolid()) return;
                        Material m = top.getType();
                        top.setType(Material.AIR, false);
                        Location from = p.getEyeLocation().add(Fx.rng().nextDouble(-1.5, 1.5), 1, Fx.rng().nextDouble(-1.5, 1.5));
                        FallingBlock fb = p.getWorld().spawnFallingBlock(from, m.createBlockData());
                        fb.setDropItem(false);
                        fb.setHurtEntities(true);
                        Location target = Fx.targetLoc(p, 80);
                        fb.setVelocity(target.toVector().subtract(from.toVector()).normalize().multiply(2.5));
                        Keys.tag(fb, OmnipotencePlugin.get().keys().thrown, p.getUniqueId().toString());
                        if (i % 4 == 0) Keys.tag(fb, OmnipotencePlugin.get().keys().boom, p.getUniqueId().toString());
                        Fx.sound(from, Sound.BLOCK_STONE_BREAK, 1f, 0.6f);
                    });
                    return true;
                }));

        r.add(Power.active("zero_gravity", "Zero Gravity", Material.PHANTOM_MEMBRANE, TELEKINESIS, 20,
                "Switch gravity off in an area: everything floats helplessly for 8 seconds.", p -> {
                    Location c = Fx.targetLoc(p, 80);
                    Set<Entity> floating = new HashSet<>();
                    Fx.sound(c, Sound.BLOCK_BEACON_DEACTIVATE, 2f, 2f);
                    Fx.repeat(160, 1, i -> {
                        if (i % 10 == 0) Fx.ring(c, 14, Particle.END_ROD, 40);
                        for (Entity e : c.getWorld().getNearbyEntities(c, 14, 14, 14)) {
                            if (e.equals(p) || (e instanceof LivingEntity le && !enemy(le, p))) continue;
                            if (e instanceof Player pl) { Fx.quietEffect(pl, PotionEffectType.LEVITATION, 10, 0); continue; }
                            if (floating.add(e)) { e.setGravity(false); e.setVelocity(new Vector(Fx.rng().nextDouble(-0.05, 0.05), 0.08, Fx.rng().nextDouble(-0.05, 0.05))); }
                        }
                        if (i == 159) for (Entity e : floating) if (e.isValid()) e.setGravity(true);
                    });
                    return true;
                }));

        r.add(Power.active("choke", "Telekinetic Choke", Material.IRON_BARS, TELEKINESIS, 12,
                "Lift a creature into the air by its throat and crush it for 3 seconds.", p -> {
                    LivingEntity e = Fx.targetEntity(p, 50);
                    if (e == null) return false;
                    Location hold = e.getLocation().add(0, 3, 0);
                    Fx.repeat(60, 1, i -> {
                        if (!e.isValid()) return;
                        Location l = hold.clone();
                        l.setDirection(e.getLocation().getDirection());
                        e.teleport(l);
                        e.setVelocity(new Vector(0, 0, 0));
                        e.setFallDistance(0);
                        e.getWorld().spawnParticle(Particle.WITCH, e.getEyeLocation(), 3, 0.2, 0.2, 0.2, 0);
                        if (i % 10 == 0) Fx.damage(e, 2.5, p);
                    });
                    Fx.sound(e.getLocation(), Sound.ENTITY_PLAYER_HURT_DROWN, 1.5f, 0.6f);
                    return true;
                }));

        r.add(Power.active("force_wall", "Force Wall", Material.LIGHT_BLUE_STAINED_GLASS_PANE, TELEKINESIS, 8,
                "Push a giant invisible wall forward that shoves everything in front of you.", p -> {
                    Vector d = p.getLocation().getDirection().setY(0);
                    if (d.lengthSquared() < 0.01) return false;
                    d.normalize();
                    Vector side = new Vector(-d.getZ(), 0, d.getX());
                    Location start = p.getLocation();
                    final Vector dir = d;
                    Fx.sound(start, Sound.ENTITY_WIND_CHARGE_WIND_BURST, 3f, 0.5f);
                    Fx.repeat(30, 1, i -> {
                        Location c = start.clone().add(dir.clone().multiply(2 + i));
                        for (int w = -6; w <= 6; w += 2) for (int y = 0; y <= 4; y += 2)
                            Fx.dust(c.clone().add(side.clone().multiply(w)).add(0, y, 0), Fx.rainbow(i / 30.0 + w / 12.0), 1.4f, 1, 0.1);
                        for (Entity e : c.getWorld().getNearbyEntities(c, 7, 3, 7)) {
                            if (e.equals(p)) continue;
                            Vector rel = e.getLocation().toVector().subtract(start.toVector());
                            double along = rel.dot(dir);
                            if (Math.abs(along - (2 + i)) < 1.6) e.setVelocity(dir.clone().multiply(1.6).setY(0.3));
                        }
                    });
                    return true;
                }));

        r.add(Power.active("cyclone", "Cyclone", Material.WIND_CHARGE, TELEKINESIS, 20,
                "Everything around you is swept into orbit... then flung away.", p -> {
                    List<LivingEntity> caught = new ArrayList<>();
                    for (LivingEntity e : Fx.nearby(p.getLocation(), 12, p)) if (enemy(e, p)) caught.add(e);
                    if (caught.isEmpty()) return false;
                    Fx.repeat(61, 1, i -> {
                        for (int k = 0; k < caught.size(); k++) {
                            LivingEntity e = caught.get(k);
                            if (!e.isValid()) continue;
                            if (i == 60) { Fx.knock(e, p.getLocation(), 3.5, 1.2); Fx.damage(e, 8, p); continue; }
                            double a = i * 0.25 + k * Math.PI * 2 / caught.size();
                            Location to = p.getLocation().add(Math.cos(a) * 5, 1.5 + Math.sin(i * 0.2 + k) * 0.8, Math.sin(a) * 5);
                            Fx.pull(e, to, Math.min(1.4, to.distance(e.getLocation())));
                            e.setFallDistance(0);
                        }
                        p.getWorld().spawnParticle(Particle.CLOUD, p.getLocation().add(0, 1, 0), 6, 3, 1, 3, 0.05);
                    });
                    Fx.sound(p.getLocation(), Sound.ENTITY_BREEZE_IDLE_GROUND, 3f, 0.5f);
                    return true;
                }));

        r.add(Power.active("mass_fling", "Mass Fling", Material.SLIME_BLOCK, TELEKINESIS, 12,
                "Launch every enemy around you high into the sky.", p -> {
                    int n = 0;
                    for (LivingEntity e : Fx.nearby(p.getLocation(), 16, p)) {
                        if (!enemy(e, p)) continue;
                        e.setVelocity(new Vector(Fx.rng().nextDouble(-0.4, 0.4), 3.2, Fx.rng().nextDouble(-0.4, 0.4)));
                        e.getWorld().spawnParticle(Particle.CLOUD, e.getLocation(), 15, 0.3, 0.1, 0.3, 0.1);
                        n++;
                    }
                    Fx.sound(p.getLocation(), Sound.ENTITY_SLIME_JUMP, 2f, 0.5f);
                    return n > 0;
                }));

        // ---------------- MOVEMENT ----------------

        r.add(Power.active("warp_strike", "Warp Strike", Material.NETHERITE_SWORD, MOVEMENT, 4,
                "Teleport behind your target and strike it.", p -> {
                    LivingEntity e = Fx.targetEntity(p, 60);
                    if (e == null) return false;
                    Vector back = e.getLocation().getDirection().setY(0);
                    if (back.lengthSquared() < 0.01) back = new Vector(1, 0, 0);
                    Location to = e.getLocation().subtract(back.normalize().multiply(1.5));
                    to.setDirection(e.getLocation().toVector().subtract(to.toVector()));
                    p.getWorld().spawnParticle(Particle.PORTAL, p.getLocation().add(0, 1, 0), 40, 0.3, 0.6, 0.3, 0.5);
                    p.teleport(to);
                    Fx.damage(e, 12, p);
                    Fx.knock(e, p.getLocation(), 1.2, 0.4);
                    e.getWorld().spawnParticle(Particle.SWEEP_ATTACK, e.getLocation().add(0, 1, 0), 3, 0.3, 0.3, 0.3, 0);
                    Fx.sound(e.getLocation(), Sound.ENTITY_PLAYER_ATTACK_CRIT, 2f, 0.8f);
                    return true;
                }));

        r.add(Power.active("phantom_rush", "Phantom Rush", Material.PHANTOM_MEMBRANE, MOVEMENT, 12,
                "Flash between up to 6 enemies, striking each one.", p -> {
                    Set<LivingEntity> done = new HashSet<>();
                    if (ArsenalPowers.nearestEnemy(p.getLocation(), p, 25, done) == null) return false;
                    Fx.repeat(6, 4, i -> {
                        LivingEntity e = ArsenalPowers.nearestEnemy(p.getLocation(), p, 25, done);
                        if (e == null) return;
                        done.add(e);
                        Location from = p.getLocation();
                        Location to = e.getLocation().add(e.getLocation().getDirection().setY(0).multiply(-1.2));
                        to.setDirection(e.getLocation().toVector().subtract(to.toVector()));
                        Vector step = to.toVector().subtract(from.toVector()).multiply(1 / 10.0);
                        Location trail = from.clone().add(0, 1, 0);
                        for (int k = 0; k < 10; k++) Fx.dust(trail.add(step), Color.fromRGB(180, 140, 255), 1.3f, 2, 0.1);
                        p.teleport(to);
                        Fx.damage(e, 8, p);
                        Fx.sound(to, Sound.ENTITY_PHANTOM_SWOOP, 1.5f, 1.4f);
                    });
                    return true;
                }));

        r.add(Power.active("dimension_door", "Dimension Door", Material.OBSIDIAN, MOVEMENT, 30,
                "Step into the next dimension: Overworld → Nether → End → Overworld.", p -> {
                    World cur = p.getWorld();
                    World.Environment next = switch (cur.getEnvironment()) {
                        case NORMAL -> World.Environment.NETHER;
                        case NETHER -> World.Environment.THE_END;
                        default -> World.Environment.NORMAL;
                    };
                    World target = null;
                    for (World w : Bukkit.getWorlds()) if (w.getEnvironment() == next) { target = w; break; }
                    if (target == null) { Text.actionBar(p, "<red>That dimension isn't loaded on this server."); return false; }
                    int x = p.getLocation().getBlockX(), z = p.getLocation().getBlockZ();
                    if (next == World.Environment.NETHER) { x /= 8; z /= 8; }
                    Location to = safeIn(target, x, z);
                    to.setDirection(p.getLocation().getDirection());
                    p.getWorld().spawnParticle(Particle.REVERSE_PORTAL, p.getLocation().add(0, 1, 0), 150, 0.5, 1, 0.5, 0.3);
                    Fx.sound(p.getLocation(), Sound.BLOCK_PORTAL_TRAVEL, 0.6f, 1.4f);
                    p.teleport(to);
                    return true;
                }));

        r.add(Power.active("portal_link", "Portal Link", Material.END_PORTAL_FRAME, MOVEMENT, 2,
                "Place two linked portals (cast twice). Anything walking in one comes out the other for 60s.", p -> {
                    Location t = Fx.targetLoc(p, 80);
                    Location[] pair = PORTALS.get(p.getUniqueId());
                    if (pair == null || pair[1] != null) {
                        PORTALS.put(p.getUniqueId(), new Location[]{t, null});
                        Text.actionBar(p, "<light_purple>Portal A placed. Cast again to place portal B.");
                        Fx.ring(t, 1.2, Particle.PORTAL, 30);
                        PowerManager.noCooldown();
                        return true;
                    }
                    pair[1] = t;
                    Location a = pair[0], b = pair[1];
                    Map<UUID, Long> recent = new HashMap<>();
                    Text.actionBar(p, "<light_purple>Portals linked for 60 seconds.");
                    Fx.repeat(600, 2, i -> {
                        if (PORTALS.get(p.getUniqueId()) != pair) return;
                        Fx.rainbowRing(a.clone().add(0, 1, 0), 1.2, 20, 1.2f);
                        Fx.rainbowRing(b.clone().add(0, 1, 0), 1.2, 20, 1.2f);
                        long now = System.currentTimeMillis();
                        for (Location[] ends : new Location[][]{{a, b}, {b, a}}) {
                            for (Entity e : ends[0].getWorld().getNearbyEntities(ends[0].clone().add(0, 1, 0), 1, 1.5, 1)) {
                                if (e instanceof FallingBlock || e instanceof ItemDisplay) continue;
                                Long last = recent.get(e.getUniqueId());
                                if (last != null && now - last < 2000) continue;
                                recent.put(e.getUniqueId(), now);
                                Location out = ends[1].clone();
                                out.setDirection(e.getLocation().getDirection());
                                e.teleport(out);
                                Fx.sound(out, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1.2f);
                            }
                        }
                        if (i == 599) PORTALS.remove(p.getUniqueId(), pair);
                    });
                    return true;
                }));

        r.add(Power.active("comet_dive", "Comet Dive", Material.FIRE_CORAL_BLOCK, MOVEMENT, 12,
                "Shoot into the sky, then crash down on your target like a comet.", p -> {
                    Location target = Fx.targetLoc(p, 120);
                    p.setVelocity(new Vector(0, 3, 0));
                    Fx.sound(p.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 2f, 0.5f);
                    boolean[] landed = {false};
                    Fx.later(18, () -> Fx.repeat(80, 1, i -> {
                        if (landed[0] || !p.isOnline()) return;
                        Vector to = target.toVector().subtract(p.getLocation().toVector());
                        p.setVelocity(to.clone().normalize().multiply(2.6));
                        p.getWorld().spawnParticle(Particle.FLAME, p.getLocation(), 15, 0.3, 0.3, 0.3, 0.05);
                        p.getWorld().spawnParticle(Particle.LAVA, p.getLocation(), 2, 0.2, 0.2, 0.2, 0);
                        if (to.length() < 3 || (i > 5 && p.isOnGround()) || i == 79) {
                            landed[0] = true;
                            p.setVelocity(new Vector(0, 0, 0));
                            p.setFallDistance(0);
                            Location c = p.getLocation();
                            Fx.explode(c, 4f, true, p);
                            c.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, c, 3, 1, 1, 1, 0);
                            for (LivingEntity e : Fx.nearby(c, 7, p)) { Fx.damage(e, 16, p); Fx.knock(e, c, 1.6, 0.8); }
                        }
                    }));
                    return true;
                }));

        r.add(Power.active("sonic_leap", "Sonic Leap", Material.RABBIT_FOOT, MOVEMENT, 2,
                "Break the sound barrier with a single colossal leap.", p -> {
                    p.setVelocity(Fx.dir(p).multiply(4).setY(Math.max(1.2, Fx.dir(p).getY() * 4)));
                    p.getWorld().spawnParticle(Particle.SONIC_BOOM, p.getLocation().add(0, 1, 0), 1, 0, 0, 0, 0);
                    Fx.ring(p.getLocation(), 2.5, Particle.CLOUD, 30);
                    Fx.sound(p.getLocation(), Sound.ENTITY_WARDEN_SONIC_BOOM, 1f, 1.6f);
                    return true;
                }));

        // ---------------- SUMMONS ----------------

        r.add(Power.active("summon_warden", "Summon Warden", Material.SCULK_CATALYST, SUMMONS, 60,
                "A Warden rises from the ground to hunt your enemies for a minute.", p -> {
                    Location l = Fx.ground(Fx.targetLoc(p, 40));
                    l.getWorld().spawnParticle(Particle.SCULK_SOUL, l, 80, 1, 0.5, 1, 0.05);
                    Warden w = SummonPowers.minion(Warden.class, l, p, 60, null);
                    LivingEntity t = SummonPowers.nearestEnemy(w, p, 40);
                    if (t != null) w.setAnger(t, 150);
                    Fx.sound(l, Sound.ENTITY_WARDEN_EMERGE, 3f, 1f);
                    return true;
                }));

        r.add(Power.active("summon_wither", "Summon Lesser Wither", Material.WITHER_SKELETON_SKULL, SUMMONS, 120,
                "Summon a weaker Wither that fights for you for 40 seconds.", p -> {
                    Location l = p.getLocation().add(0, 4, 0);
                    SummonPowers.minion(Wither.class, l, p, 40, w -> {
                        w.setInvulnerabilityTicks(0);
                        AttributeInstance max = w.getAttribute(Attribute.MAX_HEALTH);
                        if (max != null) { max.setBaseValue(120); w.setHealth(120); }
                    });
                    Fx.sound(l, Sound.ENTITY_WITHER_SPAWN, 1.5f, 1.2f);
                    return true;
                }));

        r.add(Power.active("ravager_charge", "Ravager Charge", Material.SADDLE, SUMMONS, 40,
                "Three raging Ravagers charge into your enemies.", p -> {
                    for (int i = 0; i < 3; i++) SummonPowers.minion(Ravager.class, Fx.ground(Fx.randomAround(p.getLocation(), 4)), p, 45, null);
                    Fx.sound(p.getLocation(), Sound.ENTITY_RAVAGER_ROAR, 3f, 0.8f);
                    return true;
                }));

        r.add(Power.active("doppelgangers", "Doppelgängers", Material.PLAYER_HEAD, SUMMONS, 30,
                "Four copies of you appear, wearing your gear, and fight for you.", p -> {
                    ItemStack head = new ItemStack(Material.PLAYER_HEAD);
                    SkullMeta sm = (SkullMeta) head.getItemMeta();
                    sm.setOwningPlayer(p);
                    head.setItemMeta(sm);
                    ItemStack[] armor = p.getInventory().getArmorContents();
                    ItemStack hand = p.getInventory().getItemInMainHand();
                    for (int i = 0; i < 4; i++) {
                        SummonPowers.minion(Zombie.class, Fx.ground(Fx.randomAround(p.getLocation(), 3)), p, 45, z -> {
                            z.setAdult();
                            z.setShouldBurnInDay(false);
                            z.customName(Text.mm("<rainbow>" + Text.esc(p.getName())));
                            z.setCustomNameVisible(true);
                            z.getEquipment().setHelmet(head.clone());
                            if (armor.length == 4) {
                                if (armor[2] != null) z.getEquipment().setChestplate(armor[2].clone());
                                if (armor[1] != null) z.getEquipment().setLeggings(armor[1].clone());
                                if (armor[0] != null) z.getEquipment().setBoots(armor[0].clone());
                            }
                            z.getEquipment().setItemInMainHand(hand.getType().isAir() ? new ItemStack(Material.NETHERITE_SWORD) : hand.clone());
                            z.getEquipment().setHelmetDropChance(0f);
                            z.getEquipment().setChestplateDropChance(0f);
                            z.getEquipment().setLeggingsDropChance(0f);
                            z.getEquipment().setBootsDropChance(0f);
                            z.getEquipment().setItemInMainHandDropChance(0f);
                        });
                    }
                    Fx.sound(p.getLocation(), Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 2f, 0.8f);
                    return true;
                }));

        r.add(Power.active("spectral_blades", "Spectral Blades", Material.DIAMOND_SWORD, SUMMONS, 20,
                "Six ghostly swords circle you, then fire one by one at your enemies.", p -> {
                    List<ItemDisplay> blades = new ArrayList<>();
                    for (int i = 0; i < 6; i++) blades.add(ArsenalPowers.display(p.getLocation().add(0, 1, 0), Material.DIAMOND_SWORD, 1.2f));
                    Map<ItemDisplay, LivingEntity> flying = new HashMap<>();
                    Fx.sound(p.getLocation(), Sound.ITEM_ARMOR_EQUIP_NETHERITE, 2f, 1.5f);
                    Fx.repeat(200, 1, i -> {
                        for (int k = 0; k < blades.size(); k++) {
                            ItemDisplay b = blades.get(k);
                            if (!b.isValid()) continue;
                            LivingEntity target = flying.get(b);
                            if (target == null && i > 20 && i % 15 == 0 && k == (i / 15) % blades.size()) {
                                target = ArsenalPowers.nearestEnemy(p.getLocation(), p, 25, null);
                                if (target != null) flying.put(b, target);
                            }
                            Location at;
                            if (target != null) {
                                if (!target.isValid()) { b.remove(); continue; }
                                Vector to = target.getEyeLocation().toVector().subtract(b.getLocation().toVector());
                                if (to.length() < 1.2) {
                                    Fx.damage(target, 8, p);
                                    target.getWorld().spawnParticle(Particle.CRIT, target.getEyeLocation(), 15, 0.3, 0.3, 0.3, 0.2);
                                    b.remove();
                                    continue;
                                }
                                at = b.getLocation().add(to.normalize().multiply(1.4));
                                at.setDirection(to);
                            } else {
                                double a = i * 0.12 + k * Math.PI * 2 / 6;
                                at = p.getLocation().add(Math.cos(a) * 1.8, 1.4, Math.sin(a) * 1.8);
                                at.setYaw((float) Math.toDegrees(-a));
                            }
                            b.teleport(at);
                            Fx.dust(at, Color.fromRGB(150, 240, 255), 0.8f, 1, 0.05);
                        }
                        if (i == 199) for (ItemDisplay b : blades) if (b.isValid()) b.remove();
                    });
                    return true;
                }));

        r.add(Power.active("blaze_choir", "Blaze Choir", Material.BLAZE_ROD, SUMMONS, 30,
                "Five Blazes rise around you and rain fire on your enemies.", p -> {
                    for (int i = 0; i < 5; i++)
                        SummonPowers.minion(Blaze.class, p.getLocation().add(Fx.rng().nextDouble(-3, 3), 3, Fx.rng().nextDouble(-3, 3)), p, 45, null);
                    Fx.sound(p.getLocation(), Sound.ENTITY_BLAZE_AMBIENT, 2f, 0.7f);
                    return true;
                }));

        r.add(Power.active("ender_swarm", "Ender Swarm", Material.ENDER_PEARL, SUMMONS, 30,
                "Five Endermen teleport in and tear into your enemies.", p -> {
                    for (int i = 0; i < 5; i++)
                        SummonPowers.minion(Enderman.class, Fx.ground(Fx.randomAround(p.getLocation(), 5)), p, 45, null);
                    Fx.sound(p.getLocation(), Sound.ENTITY_ENDERMAN_SCREAM, 2f, 0.7f);
                    return true;
                }));
    }

    // keep the transformation helper in one place for blades / hammer
    static Transformation scaled(float s) {
        return new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(s, s, s), new AxisAngle4f());
    }
}
