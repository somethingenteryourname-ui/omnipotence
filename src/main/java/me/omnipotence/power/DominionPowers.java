package me.omnipotence.power;

import me.omnipotence.Fx;
import me.omnipotence.Keys;
import me.omnipotence.OmnipotencePlugin;
import me.omnipotence.TempBlocks;
import me.omnipotence.Text;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Boss;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.ShulkerBullet;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.entity.Vex;
import org.bukkit.entity.Zombie;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static me.omnipotence.power.Power.Category.DIVINE;
import static me.omnipotence.power.Power.Category.MIND;
import static me.omnipotence.power.Power.Category.REALITY;

/** More reality-bending, mind and divine powers. */
final class DominionPowers {

    private DominionPowers() {}

    private record Snapshot(Location loc, double health) {}

    private static final Map<UUID, ArrayDeque<Snapshot>> HISTORY = new HashMap<>();

    private static TempBlocks temp() {
        return OmnipotencePlugin.get().tempBlocks();
    }

    private static boolean enemy(LivingEntity e, Player p) {
        return ArsenalPowers.enemy(e, p);
    }

    private static void startHistory() {
        Bukkit.getScheduler().runTaskTimer(OmnipotencePlugin.get(), () -> {
            for (UUID id : OmnipotencePlugin.get().powers().states().keySet()) {
                Player p = Bukkit.getPlayer(id);
                if (p == null || p.isDead()) continue;
                ArrayDeque<Snapshot> h = HISTORY.computeIfAbsent(id, k -> new ArrayDeque<>());
                h.addLast(new Snapshot(p.getLocation(), p.getHealth()));
                while (h.size() > 10) h.removeFirst();
            }
        }, 10L, 10L);
    }

    static void register(PowerRegistry r) {
        startHistory();

        // ---------------- REALITY & TIME ----------------

        r.add(Power.active("time_stop", "Time Stop", Material.CLOCK, REALITY, 45,
                "Stop time itself. Everything within 40 blocks freezes in place for 5 seconds - except you.", p -> {
                    Location c = p.getLocation();
                    Text.title(p, "<gray><bold>TIME STOP", "<dark_gray>Time has stopped", 0, 30, 10);
                    Fx.sound(c, Sound.BLOCK_BELL_RESONATE, 3f, 0.5f);
                    Fx.sound(c, Sound.BLOCK_BEACON_DEACTIVATE, 3f, 0.5f);
                    Map<Entity, Vector> frozen = new HashMap<>();
                    Map<TNTPrimed, Integer> fuses = new HashMap<>();
                    for (Entity e : c.getWorld().getNearbyEntities(c, 40, 40, 40)) {
                        if (e.equals(p)) continue;
                        if (e instanceof Player pl) {
                            if (!enemy(pl, p)) continue;
                            Fx.quietEffect(pl, PotionEffectType.SLOWNESS, 100, 255);
                            Fx.quietEffect(pl, PotionEffectType.MINING_FATIGUE, 100, 255);
                            ControlPowers.tempAttr(pl, Attribute.JUMP_STRENGTH, "omni_timestop", -10, 5);
                            ControlPowers.tempAttr(pl, Attribute.GRAVITY, "omni_timestop", -0.08, 5);
                            Text.title(pl, "<gray>...", "<dark_gray>time has stopped", 0, 100, 10);
                        } else if (e instanceof Mob m) {
                            if (m.hasAI()) { m.setAI(false); frozen.put(e, new Vector()); }
                        } else {
                            frozen.put(e, e.getVelocity());
                            e.setGravity(false);
                            if (e instanceof TNTPrimed t) fuses.put(t, t.getFuseTicks());
                        }
                    }
                    Fx.repeat(101, 1, i -> {
                        for (Map.Entry<Entity, Vector> f : frozen.entrySet()) {
                            Entity e = f.getKey();
                            if (!e.isValid()) continue;
                            if (i == 100) {
                                if (e instanceof Mob m) m.setAI(true);
                                else { e.setGravity(true); e.setVelocity(f.getValue()); }
                                continue;
                            }
                            e.setVelocity(new Vector(0, 0, 0));
                        }
                        for (Map.Entry<TNTPrimed, Integer> f : fuses.entrySet()) if (f.getKey().isValid() && i < 100) f.getKey().setFuseTicks(f.getValue());
                        if (i % 5 == 0) Fx.dust(c, Color.fromRGB(150, 150, 170), 3f, 60, 20);
                        if (i == 100) Fx.sound(c, Sound.BLOCK_BELL_USE, 3f, 1.5f);
                    });
                    return true;
                }));

        r.add(Power.active("rewind", "Rewind", Material.RECOVERY_COMPASS, REALITY, 20,
                "Turn back your own clock: return to where you were 5 seconds ago, with the health you had.", p -> {
                    ArrayDeque<Snapshot> h = HISTORY.get(p.getUniqueId());
                    if (h == null || h.isEmpty()) return false;
                    Snapshot s = h.peekFirst();
                    List<Snapshot> path = new ArrayList<>(h);
                    for (int i = path.size() - 1; i >= 0; i--) Fx.dust(path.get(i).loc().clone().add(0, 1, 0), Fx.rainbow(i / 10.0), 1.5f, 6, 0.2);
                    Fx.sound(p.getLocation(), Sound.BLOCK_PORTAL_TRAVEL, 0.4f, 2f);
                    if (s.loc().getWorld().equals(p.getWorld())) p.teleport(s.loc());
                    if (!OmnipotencePlugin.get().powers().isWounded(p)) {
                        AttributeInstance max = p.getAttribute(Attribute.MAX_HEALTH);
                        p.setHealth(Math.min(max == null ? 20 : max.getValue(), Math.max(p.getHealth(), s.health())));
                    }
                    h.clear();
                    return true;
                }));

        r.add(Power.active("sky_command", "Command the Sky", Material.SUNFLOWER, REALITY, 5,
                "Drag the sun across the sky: day becomes night, night becomes day.", p -> {
                    World w = p.getWorld();
                    boolean day = w.getTime() < 12300 || w.getTime() > 23850;
                    long target = day ? 14000 : 1000;
                    long start = w.getTime();
                    long dist = ((target - start) % 24000 + 24000) % 24000;
                    Fx.repeat(40, 1, i -> w.setTime(start + dist * (i + 1) / 40));
                    Text.broadcast(day ? "<dark_blue>☾ The Omnipotent pulls the night across the sky." : "<yellow>☀ The Omnipotent commands the sun to rise.");
                    return true;
                }));

        r.add(Power.active("weather_lord", "Lord of Storms", Material.GRAY_DYE, REALITY, 5,
                "Cycle the weather: clear → rain → thunderstorm.", p -> {
                    World w = p.getWorld();
                    if (w.isThundering()) { w.setStorm(false); w.setThundering(false); w.setClearWeatherDuration(12000); Text.actionBar(p, "<yellow>Clear skies."); }
                    else if (w.hasStorm()) { w.setThundering(true); w.setThunderDuration(6000); Text.actionBar(p, "<gray>Thunderstorm."); }
                    else { w.setStorm(true); w.setWeatherDuration(6000); Text.actionBar(p, "<aqua>Rain."); }
                    Fx.lightning(Fx.ground(Fx.randomAround(p.getLocation(), 20)), p);
                    return true;
                }));

        r.add(Power.active("flatten", "Flatten", Material.SMOOTH_STONE_SLAB, REALITY, 20,
                "Wipe everything above the ground flat in a huge circle.", p -> {
                    if (!Fx.destructionAllowed()) return false;
                    Location c = Fx.ground(Fx.targetLoc(p, 80));
                    int baseY = c.getBlockY();
                    Fx.repeat(25, 1, y -> {
                        for (int x = -14; x <= 14; x++) for (int z = -14; z <= 14; z++) {
                            if (x * x + z * z > 196) continue;
                            Block b = c.getWorld().getBlockAt(c.getBlockX() + x, baseY + 24 - y, c.getBlockZ() + z);
                            if (Fx.breakable(b)) b.setType(Material.AIR, false);
                        }
                        if (y % 5 == 0) Fx.sound(c, Sound.BLOCK_GRAVEL_BREAK, 3f, 0.5f);
                    });
                    c.getWorld().spawnParticle(Particle.CLOUD, c, 200, 10, 2, 10, 0.05);
                    return true;
                }));

        r.add(Power.active("pillar_eruption", "Pillar Eruption", Material.BASALT, REALITY, 10,
                "Stone pillars blast out of the ground under your enemies.", p -> {
                    Location t = Fx.targetLoc(p, 80);
                    List<Location> spots = new ArrayList<>();
                    for (LivingEntity e : Fx.nearby(t, 18, p)) if (enemy(e, p) && spots.size() < 8) spots.add(e.getLocation());
                    while (spots.size() < 5) spots.add(Fx.ground(Fx.randomAround(t, 8)));
                    for (Location s : spots) {
                        Location base = Fx.ground(s);
                        Fx.repeat(7, 1, y -> {
                            for (int dx = 0; dx <= 1; dx++) for (int dz = 0; dz <= 1; dz++) {
                                Block b = base.clone().add(dx, y, dz).getBlock();
                                if (b.getType().isAir() || b.isReplaceable()) temp().set(b, Material.POLISHED_BASALT, 15);
                            }
                            if (y == 0) {
                                for (LivingEntity e : Fx.nearby(base, 2.5, p)) { e.setVelocity(new Vector(0, 2, 0)); Fx.damage(e, 8, p); }
                                Fx.sound(base, Sound.BLOCK_BASALT_PLACE, 2f, 0.5f);
                            }
                        });
                    }
                    return true;
                }));

        r.add(Power.active("sinkhole", "Sinkhole", Material.COARSE_DIRT, REALITY, 15,
                "The ground under your target collapses into a deep pit.", p -> {
                    if (!Fx.destructionAllowed()) return false;
                    Location c = Fx.ground(Fx.targetLoc(p, 80));
                    Fx.sound(c, Sound.BLOCK_ROOTED_DIRT_BREAK, 3f, 0.4f);
                    Fx.repeat(12, 2, d -> {
                        for (Block b : Fx.surface(c, 5)) {
                            Block x = c.getWorld().getBlockAt(b.getX(), c.getBlockY() - 1 - d, b.getZ());
                            if (!Fx.breakable(x)) continue;
                            x.getWorld().spawnParticle(Particle.BLOCK, x.getLocation().add(0.5, 0.5, 0.5), 3, 0.3, 0.3, 0.3, 0, x.getBlockData());
                            x.setType(Material.AIR, false);
                        }
                        for (LivingEntity e : Fx.nearby(c, 6, p)) e.setVelocity(new Vector(0, -0.6, 0));
                    });
                    return true;
                }));

        r.add(Power.active("chaos_rift", "Chaos Rift", Material.CRYING_OBSIDIAN, REALITY, 20,
                "Tear open a rift: everything near it is randomly thrown through space for 6 seconds.", p -> {
                    Location c = Fx.targetLoc(p, 80).add(0, 2, 0);
                    Fx.repeat(120, 1, i -> {
                        c.getWorld().spawnParticle(Particle.REVERSE_PORTAL, c, 25, 0.3, 1.5, 0.3, 0.05);
                        c.getWorld().spawnParticle(Particle.PORTAL, c, 25, 0.5, 1.5, 0.5, 0.5);
                        if (i % 20 != 0) return;
                        Fx.sound(c, Sound.ENTITY_ENDERMAN_TELEPORT, 2f, 0.5f);
                        for (LivingEntity e : Fx.nearby(c, 12, p)) {
                            if (!enemy(e, p)) continue;
                            Location to = Fx.ground(Fx.randomAround(c, 15));
                            to.setDirection(new Vector(Fx.rng().nextDouble(-1, 1), 0, Fx.rng().nextDouble(-1, 1)));
                            e.teleport(to);
                            Fx.damage(e, 2, p);
                        }
                    });
                    return true;
                }));

        r.add(Power.active("nether_rift", "Nether Rift", Material.NETHERRACK, REALITY, 25,
                "Drag the Nether into this world. The land around your target burns for 30 seconds.", p -> {
                    Location c = Fx.ground(Fx.targetLoc(p, 80));
                    for (Block b : Fx.surface(c, 12)) {
                        if (!b.getType().isSolid() || !Fx.breakable(b)) continue;
                        int roll = Fx.rng().nextInt(100);
                        Material m = roll < 60 ? Material.NETHERRACK : roll < 75 ? Material.MAGMA_BLOCK : roll < 92 ? Material.SOUL_SAND : Material.LAVA;
                        temp().set(b, m, 30);
                        Block up = b.getRelative(BlockFace.UP);
                        if (m == Material.NETHERRACK && Fx.rng().nextInt(6) == 0 && up.getType().isAir()) temp().set(up, Material.FIRE, 30);
                    }
                    Fx.repeat(60, 10, i -> c.getWorld().spawnParticle(Particle.ASH, c.clone().add(0, 4, 0), 150, 10, 4, 10, 0));
                    Fx.sound(c, Sound.AMBIENT_NETHER_WASTES_MOOD, 4f, 0.6f);
                    Fx.sound(c, Sound.ENTITY_GHAST_SCREAM, 3f, 0.6f);
                    return true;
                }));

        r.add(Power.active("end_rift", "End Rift", Material.END_STONE, REALITY, 25,
                "Pull a piece of the End into this world, with shulker bullets hunting your enemies.", p -> {
                    Location c = Fx.ground(Fx.targetLoc(p, 80));
                    for (Block b : Fx.surface(c, 12)) if (b.getType().isSolid() && Fx.breakable(b)) temp().set(b, Material.END_STONE, 30);
                    for (int k = 0; k < 4; k++) {
                        Location pl = Fx.ground(Fx.randomAround(c, 9));
                        for (int y = 0; y < 5; y++) {
                            Block b = pl.clone().add(0, y, 0).getBlock();
                            if (b.getType().isAir()) temp().set(b, y == 4 ? Material.END_ROD : Material.PURPUR_PILLAR, 30);
                        }
                    }
                    int n = 0;
                    for (LivingEntity e : Fx.nearby(c, 25, p)) {
                        if (!enemy(e, p) || n++ >= 8) continue;
                        Location from = c.clone().add(0, 6, 0);
                        from.getWorld().spawn(from, ShulkerBullet.class, sb -> { sb.setShooter(p); sb.setTarget(e); });
                    }
                    c.getWorld().spawnParticle(Particle.PORTAL, c.clone().add(0, 2, 0), 300, 8, 2, 8, 0.5);
                    Fx.sound(c, Sound.BLOCK_END_PORTAL_SPAWN, 2f, 1.2f);
                    return true;
                }));

        // ---------------- MIND ----------------

        r.add(Power.active("mass_mind_control", "Army of Minds", Material.SCULK_CATALYST, MIND, 40,
                "Take over the mind of every mob within 20 blocks. They fight for you for a minute.", p -> {
                    NamespacedKey key = OmnipotencePlugin.get().keys().minion;
                    int n = 0;
                    for (LivingEntity e : Fx.nearby(p.getLocation(), 20, p)) {
                        if (!(e instanceof Mob m) || e instanceof Boss) continue;
                        Keys.tag(m, key, p.getUniqueId().toString());
                        m.setTarget(SummonPowers.nearestEnemy(m, p, 30));
                        m.getWorld().spawnParticle(Particle.WITCH, m.getEyeLocation(), 15, 0.3, 0.3, 0.3, 0);
                        Fx.later(1200, () -> { if (m.isValid()) { m.getPersistentDataContainer().remove(key); m.setTarget(null); } });
                        n++;
                    }
                    Fx.sound(p.getLocation(), Sound.ENTITY_EVOKER_PREPARE_WOLOLO, 3f, 0.6f);
                    return n > 0;
                }));

        r.add(Power.active("puppet_master", "Puppet Master", Material.STRING, MIND, 20,
                "Control a creature or player like a puppet - it follows your crosshair for 5 seconds.", p -> {
                    LivingEntity e = Fx.targetEntity(p, 50);
                    if (e == null) return false;
                    if (e instanceof Player pl) Text.title(pl, "<dark_purple><bold>PUPPET", "<gray>Your body is not your own", 0, 100, 10);
                    Fx.repeat(100, 1, i -> {
                        if (!e.isValid() || !p.isOnline()) return;
                        Location to = Fx.eye(p).add(Fx.dir(p).multiply(8));
                        Vector v = to.toVector().subtract(e.getLocation().toVector());
                        e.setVelocity(v.length() > 0.3 ? v.normalize().multiply(Math.min(1.2, v.length() / 3)) : new Vector());
                        e.setFallDistance(0);
                        if (i % 3 == 0) {
                            Vector step = e.getEyeLocation().toVector().subtract(Fx.eye(p).toVector()).multiply(1 / 12.0);
                            Location l = Fx.eye(p);
                            for (int k = 0; k < 12; k++) Fx.dust(l.add(step), Color.fromRGB(200, 200, 230), 0.5f, 1, 0);
                        }
                    });
                    return true;
                }));

        r.add(Power.active("nightmare", "Nightmare", Material.WITHER_ROSE, MIND, 25,
                "Trap a player in a nightmare: monsters only THEY can see surround and attack them.", p -> {
                    LivingEntity e = Fx.targetEntity(p, 50);
                    if (!(e instanceof Player victim)) return false;
                    Fx.effect(victim, PotionEffectType.DARKNESS, 300, 0);
                    Text.title(victim, "<dark_red><bold>NIGHTMARE", "<gray>they're all around you...", 5, 60, 20);
                    for (int i = 0; i < 6; i++) {
                        Location l = Fx.ground(Fx.randomAround(victim.getLocation(), 6));
                        Zombie z = SummonPowers.minion(Zombie.class, l, p, 15, zz -> {
                            zz.setShouldBurnInDay(false);
                            zz.setAdult();
                            zz.setSilent(true);
                        });
                        z.setTarget(victim);
                        for (Player o : Bukkit.getOnlinePlayers()) if (!o.equals(victim)) o.hideEntity(OmnipotencePlugin.get(), z);
                    }
                    victim.playSound(victim.getLocation(), Sound.AMBIENT_CAVE, 2f, 0.5f);
                    return true;
                }));

        r.add(Power.active("kneel", "Kneel", Material.ANVIL, MIND, 20,
                "Command every player near you to kneel - they're pinned to the ground for 4 seconds.", p -> {
                    int n = 0;
                    for (LivingEntity e : Fx.nearby(p.getLocation(), 20, p)) {
                        if (!enemy(e, p)) continue;
                        Fx.quietEffect(e, PotionEffectType.SLOWNESS, 80, 255);
                        ControlPowers.tempAttr(e, Attribute.JUMP_STRENGTH, "omni_kneel", -10, 4);
                        e.setVelocity(new Vector(0, -1.5, 0));
                        e.getWorld().spawnParticle(Particle.BLOCK, e.getLocation(), 20, 0.4, 0.1, 0.4, 0, Material.STONE.createBlockData());
                        if (e instanceof Player pl) Text.title(pl, "<gold><bold>KNEEL", "<gray>before " + Text.esc(p.getName()), 0, 70, 10);
                        n++;
                    }
                    Fx.sound(p.getLocation(), Sound.BLOCK_ANVIL_LAND, 2f, 0.3f);
                    return n > 0;
                }));

        r.add(Power.active("mind_scramble", "Mind Scramble", Material.PUFFERFISH, MIND, 20,
                "Scramble a player's thoughts: their hotbar gets shuffled and their vision spins.", p -> {
                    LivingEntity e = Fx.targetEntity(p, 50);
                    if (!(e instanceof Player victim)) return false;
                    List<ItemStack> bar = new ArrayList<>();
                    for (int i = 0; i < 9; i++) bar.add(victim.getInventory().getItem(i));
                    java.util.Collections.shuffle(bar);
                    for (int i = 0; i < 9; i++) victim.getInventory().setItem(i, bar.get(i));
                    Fx.effect(victim, PotionEffectType.NAUSEA, 200, 0);
                    victim.getWorld().spawnParticle(Particle.WITCH, victim.getEyeLocation(), 30, 0.3, 0.3, 0.3, 0);
                    Text.actionBar(victim, "<light_purple>Your thoughts have been scrambled!");
                    return true;
                }));

        r.add(Power.active("soul_rip", "Soul Rip", Material.SOUL_LANTERN, MIND, 15,
                "Tear the soul out of a creature. It takes heavy damage and its soul serves you.", p -> {
                    LivingEntity e = Fx.targetEntity(p, 40);
                    if (e == null) return false;
                    Fx.damage(e, 16, p);
                    Fx.effect(e, PotionEffectType.SLOWNESS, 100, 2);
                    Fx.effect(e, PotionEffectType.WEAKNESS, 100, 2);
                    e.getWorld().spawnParticle(Particle.SCULK_SOUL, e.getEyeLocation(), 40, 0.3, 0.5, 0.3, 0.1);
                    Fx.sound(e.getLocation(), Sound.PARTICLE_SOUL_ESCAPE, 3f, 0.6f);
                    SummonPowers.minion(Vex.class, e.getEyeLocation(), p, 30, null);
                    return true;
                }));

        // ---------------- DIVINE ----------------

        r.add(Power.active("holy_nova", "Holy Nova", Material.GLOWSTONE, DIVINE, 12,
                "Explode with holy light: enemies around you burn while you are healed.", p -> {
                    Location c = p.getLocation().add(0, 1, 0);
                    c.getWorld().spawnParticle(Particle.END_ROD, c, 200, 0.2, 0.2, 0.2, 0.6);
                    Fx.repeat(12, 1, i -> Fx.ring(p.getLocation().add(0, 0.5, 0), 1 + i, Particle.END_ROD, 24 + i * 6));
                    Fx.sound(c, Sound.BLOCK_BEACON_POWER_SELECT, 3f, 1.6f);
                    for (LivingEntity e : Fx.nearby(c, 12, p)) {
                        if (!enemy(e, p)) continue;
                        Fx.damage(e, 12, p);
                        e.setFireTicks(80);
                        Fx.effect(e, PotionEffectType.GLOWING, 200, 0);
                    }
                    if (!OmnipotencePlugin.get().powers().isWounded(p)) {
                        AttributeInstance max = p.getAttribute(Attribute.MAX_HEALTH);
                        p.setHealth(Math.min(max == null ? 20 : max.getValue(), p.getHealth() + 8));
                    }
                    return true;
                }));

        r.add(Power.active("holy_pillar", "Pillar of Light", Material.END_ROD, DIVINE, 15,
                "A blinding pillar of holy light burns everything at your target for 4 seconds.", p -> {
                    Location c = Fx.ground(Fx.targetLoc(p, 120));
                    Fx.sound(c, Sound.BLOCK_BEACON_ACTIVATE, 4f, 1.5f);
                    Fx.repeat(40, 2, i -> {
                        for (int y = 0; y < 60; y += 2) Fx.dust(c.clone().add(0, y, 0), y % 4 == 0 ? Color.WHITE : Color.fromRGB(255, 230, 120), 3.5f, 3, 0.8);
                        c.getWorld().spawnParticle(Particle.END_ROD, c, 10, 1.5, 0.2, 1.5, 0.05);
                        if (i % 5 == 0) for (LivingEntity e : Fx.nearby(c, 3.5, p)) {
                            if (!enemy(e, p)) continue;
                            Fx.damage(e, 4, p);
                            Fx.quietEffect(e, PotionEffectType.BLINDNESS, 40, 0);
                            e.setFireTicks(40);
                        }
                    });
                    return true;
                }));

        r.add(Power.active("sword_rain", "Rain of Blades", Material.GOLDEN_SWORD, DIVINE, 20,
                "Golden swords rain from the heavens onto your target.", p -> {
                    Location t = Fx.targetLoc(p, 100);
                    Fx.repeat(30, 2, i -> {
                        Location from = Fx.randomAround(t, 8).add(0, 22, 0);
                        ItemDisplay d = ArsenalPowers.display(from, Material.GOLDEN_SWORD, 2.2f);
                        d.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f((float) Math.toRadians(-135), 0, 0, 1),
                                new Vector3f(2.2f, 2.2f, 2.2f), new AxisAngle4f()));
                        d.setGlowing(true);
                        Fx.repeat(40, 1, k -> {
                            if (!d.isValid()) return;
                            Location l = d.getLocation().subtract(0, 1.6, 0);
                            if (l.getBlock().getType().isSolid() || k == 39) {
                                for (LivingEntity e : Fx.nearby(l, 2, p)) Fx.damage(e, 6, p);
                                l.getWorld().spawnParticle(Particle.END_ROD, l, 15, 0.3, 0.3, 0.3, 0.2);
                                Fx.sound(l, Sound.ITEM_TRIDENT_HIT_GROUND, 1f, 1.4f);
                                d.remove();
                                return;
                            }
                            d.teleport(l);
                        });
                    });
                    return true;
                }));

        r.add(Power.active("angel_strike", "Angel Strike", Material.FEATHER, DIVINE, 15,
                "Rise on wings of light, then dive onto your target with holy lightning.", p -> {
                    Location target = Fx.targetLoc(p, 100);
                    p.setVelocity(new Vector(0, 2.2, 0));
                    Fx.sound(p.getLocation(), Sound.ITEM_ELYTRA_FLYING, 1f, 1.5f);
                    boolean[] landed = {false};
                    Fx.later(14, () -> Fx.repeat(60, 1, i -> {
                        if (landed[0] || !p.isOnline()) return;
                        Vector to = target.toVector().subtract(p.getLocation().toVector());
                        p.setVelocity(to.clone().normalize().multiply(2.4));
                        p.getWorld().spawnParticle(Particle.END_ROD, p.getLocation().add(0, 1, 0), 8, 0.3, 0.3, 0.3, 0.02);
                        if (to.length() < 2.5 || (i > 5 && p.isOnGround()) || i == 59) {
                            landed[0] = true;
                            p.setVelocity(new Vector());
                            p.setFallDistance(0);
                            Location c = p.getLocation();
                            for (int k = 0; k < 4; k++) {
                                double a = Math.PI / 2 * k;
                                Fx.lightning(c.clone().add(Math.cos(a) * 3, 0, Math.sin(a) * 3), p);
                            }
                            for (LivingEntity e : Fx.nearby(c, 6, p)) { if (enemy(e, p)) { Fx.damage(e, 14, p); Fx.knock(e, c, 1.4, 0.6); } }
                        }
                    }));
                    return true;
                }));

        r.add(Power.active("avatar", "Avatar State", Material.BEACON, DIVINE, 120,
                "Your ultimate: become a Titan of fire and lightning at blinding speed, invincible, for 20 seconds.", p -> {
                    PowerManager pm = OmnipotencePlugin.get().powers();
                    PowerManager.State s = pm.state(p);
                    if (s == null) return false;
                    List<Power> added = new ArrayList<>();
                    for (String id : new String[]{"invincibility", "titan_form", "inferno_form", "storm_form", "speedster_form", "flight"}) {
                        Power pw = OmnipotencePlugin.get().registry().get(id);
                        if (pw != null && !s.enabled.contains(id)) { pm.enablePassive(p, pw); added.add(pw); }
                    }
                    Text.broadcast("<rainbow><bold>" + Text.esc(p.getName()) + " HAS ENTERED THE AVATAR STATE</bold></rainbow>");
                    p.getWorld().strikeLightningEffect(p.getLocation());
                    Fx.sound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 3f, 0.8f);
                    Fx.repeat(400, 2, i -> {
                        if (!p.isOnline()) return;
                        Fx.rainbowRing(p.getLocation().add(0, 0.2, 0), 2.5, 30, 1.6f);
                    });
                    Fx.later(400, () -> {
                        if (!p.isOnline() || pm.state(p) == null) return;
                        for (Power pw : added) pm.disablePassive(p, pw);
                        OmnipotencePlugin.get().powerBar().refresh(p);
                        Text.actionBar(p, "<gray>The Avatar State fades.");
                    });
                    return true;
                }));
    }
}
