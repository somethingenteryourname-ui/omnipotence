package me.omnipotence.power;

import me.omnipotence.Fx;
import me.omnipotence.OmnipotencePlugin;
import me.omnipotence.Text;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.TreeType;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static me.omnipotence.power.Power.Category.WORLD;

public final class WorldPowers {

    private WorldPowers() {}

    private static final Map<UUID, Long> FROZEN = new HashMap<>();
    private static BukkitTask freezeTask;

    private static boolean canPlace(Block b) {
        return b.getType().isAir() || b.isLiquid() || b.isReplaceable();
    }

    public static void unfreezeAll() {
        FROZEN.clear();
        if (freezeTask != null) { freezeTask.cancel(); freezeTask = null; }
    }

    static void register(PowerRegistry r) {

        r.add(Power.active("day", "Command the Sun", Material.SUNFLOWER, WORLD, 5,
                "Make it daytime instantly.", p -> {
                    p.getWorld().setTime(1000);
                    Text.broadcast("<yellow>☀ The Omnipotent commands the sun to rise.");
                    return true;
                }));

        r.add(Power.active("night", "Command the Moon", Material.BLACK_CANDLE, WORLD, 5,
                "Make it nighttime instantly.", p -> {
                    p.getWorld().setTime(14000);
                    Text.broadcast("<dark_blue>☾ The Omnipotent brings the night.");
                    return true;
                }));

        r.add(Power.active("freeze_time", "Freeze Time", Material.CLOCK, WORLD, 10,
                "Stop the sun and moon in the sky (cast again to unfreeze).", p -> {
                    World w = p.getWorld();
                    if (FROZEN.remove(w.getUID()) != null) {
                        Text.broadcast("<aqua>⌛ Time flows again.");
                        return true;
                    }
                    FROZEN.put(w.getUID(), w.getFullTime());
                    if (freezeTask == null) {
                        freezeTask = Bukkit.getScheduler().runTaskTimer(OmnipotencePlugin.get(), () -> {
                            for (Map.Entry<UUID, Long> e : FROZEN.entrySet()) {
                                World fw = Bukkit.getWorld(e.getKey());
                                if (fw != null && fw.getFullTime() != e.getValue()) fw.setFullTime(e.getValue());
                            }
                        }, 1L, 1L);
                    }
                    Text.broadcast("<aqua>⌛ The Omnipotent has frozen time.");
                    return true;
                }));

        r.add(Power.active("clear_weather", "Clear Skies", Material.LIGHT_BLUE_DYE, WORLD, 5,
                "Clear the weather.", p -> {
                    World w = p.getWorld();
                    w.setStorm(false);
                    w.setThundering(false);
                    w.setClearWeatherDuration(12000);
                    return true;
                }));

        r.add(Power.active("thunderstorm", "Summon Storm", Material.GRAY_DYE, WORLD, 5,
                "Bring a raging thunderstorm.", p -> {
                    World w = p.getWorld();
                    w.setStorm(true);
                    w.setThundering(true);
                    w.setWeatherDuration(6000);
                    w.setThunderDuration(6000);
                    return true;
                }));

        r.add(Power.active("world_storm", "Wrath of the Heavens", Material.END_ROD, WORLD, 90,
                "Lightning hunts down every other player on the server for 20 seconds.", p -> {
                    Text.broadcast("<yellow><bold>⚡ THE HEAVENS ARE ANGRY ⚡");
                    p.getWorld().setStorm(true);
                    p.getWorld().setThundering(true);
                    Fx.repeat(20, 20, i -> {
                        for (Player o : Bukkit.getOnlinePlayers()) {
                            if (o.equals(p)) continue;
                            Location l = Fx.ground(Fx.randomAround(o.getLocation(), 10));
                            Fx.lightning(l, p);
                        }
                    });
                    return true;
                }));

        r.add(Power.active("raise_mountain", "Raise Mountain", Material.STONE, WORLD, 30,
                "A whole mountain rises out of the ground.", p -> {
                    Location base = Fx.ground(Fx.targetLoc(p, 120)).subtract(0, 1, 0);
                    int R = 14, H = 30;
                    int[][] height = new int[R * 2 + 1][R * 2 + 1];
                    for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) {
                        double d = Math.sqrt(x * x + z * z) / R;
                        height[x + R][z + R] = d >= 1 ? 0 : (int) (H * Math.pow(1 - d, 1.4) + Fx.rng().nextInt(3));
                    }
                    Fx.sound(base, Sound.BLOCK_ANVIL_LAND, 4f, 0.3f);
                    Fx.repeat(H + 3, 2, y -> {
                        for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) {
                            int h = height[x + R][z + R];
                            if (y > h) continue;
                            Block b = base.clone().add(x, y, z).getBlock();
                            if (!canPlace(b)) continue;
                            Material m = y == h ? (y > H * 0.6 ? Material.SNOW_BLOCK : (y > H * 0.3 ? Material.STONE : Material.GRASS_BLOCK))
                                    : (Fx.rng().nextInt(6) == 0 ? Material.ANDESITE : Material.STONE);
                            b.setType(m, false);
                        }
                        if (y % 4 == 0) Fx.sound(base, Sound.BLOCK_STONE_PLACE, 3f, 0.5f);
                        base.getWorld().spawnParticle(Particle.BLOCK, base.clone().add(0, y, 0), 40, R / 2.0, 1, R / 2.0, 0, Material.STONE.createBlockData());
                    });
                    return true;
                }));

        r.add(Power.active("stone_wall", "Wall of Stone", Material.POLISHED_BLACKSTONE_BRICKS, WORLD, 8,
                "A huge wall erupts from the ground in front of you (30s).", p -> {
                    Vector d = p.getLocation().getDirection().setY(0);
                    if (d.lengthSquared() < 0.01) return false;
                    d.normalize();
                    Vector side = new Vector(-d.getZ(), 0, d.getX());
                    Location c = p.getLocation().add(d.clone().multiply(4));
                    Fx.repeat(9, 1, y -> {
                        for (int w = -8; w <= 8; w++) {
                            Block b = c.clone().add(side.clone().multiply(w)).add(0, y - 1, 0).getBlock();
                            if (canPlace(b)) OmnipotencePlugin.get().tempBlocks().set(b, Material.POLISHED_BLACKSTONE_BRICKS, 30);
                        }
                        Fx.sound(c, Sound.BLOCK_STONE_PLACE, 2f, 0.6f);
                    });
                    return true;
                }));

        r.add(Power.active("sky_bridge", "Sky Bridge", Material.QUARTZ_BLOCK, WORLD, 5,
                "Build a glowing bridge in the direction you look.", p -> {
                    Vector d = Fx.dir(p);
                    Vector flat = d.clone().setY(0);
                    if (flat.lengthSquared() < 0.01) return false;
                    flat.normalize();
                    Vector side = new Vector(-flat.getZ(), 0, flat.getX());
                    Location start = p.getLocation().subtract(0, 1, 0);
                    Vector step = flat.clone().add(new Vector(0, Math.max(-0.7, Math.min(0.7, d.getY())), 0));
                    Fx.repeat(30, 1, i -> {
                        for (int k = 0; k < 2; k++) {
                            Location l = start.clone().add(step.clone().multiply(i * 2 + k));
                            for (int w = -1; w <= 1; w++) {
                                Block b = l.clone().add(side.clone().multiply(w)).getBlock();
                                if (canPlace(b)) b.setType(w == 0 && (i * 2 + k) % 6 == 0 ? Material.SEA_LANTERN : Material.QUARTZ_BLOCK, false);
                            }
                        }
                        Fx.sound(start, Sound.BLOCK_AMETHYST_BLOCK_PLACE, 1f, 1.2f);
                    });
                    return true;
                }));

        r.add(Power.active("floating_island", "Floating Island", Material.MOSS_BLOCK, WORLD, 40,
                "Create a floating island in the sky.", p -> {
                    Location c = Fx.targetLoc(p, 100).add(0, 20, 0);
                    int R = 9;
                    for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) {
                        double d = Math.sqrt(x * x + z * z);
                        if (d > R) continue;
                        int depth = (int) ((R - d) * 0.9) + 1 + Fx.rng().nextInt(2);
                        for (int y = 0; y < depth; y++) {
                            Block b = c.clone().add(x, -y, z).getBlock();
                            if (!canPlace(b)) continue;
                            b.setType(y == 0 ? Material.GRASS_BLOCK : (y < 3 ? Material.DIRT : Material.STONE), false);
                        }
                    }
                    c.getWorld().generateTree(c.clone().add(0, 1, 0), TreeType.CHERRY);
                    c.getWorld().generateTree(c.clone().add(4, 1, 3), TreeType.TREE);
                    c.getWorld().spawnParticle(Particle.CLOUD, c, 200, R, 2, R, 0.02);
                    Fx.sound(c, Sound.BLOCK_BEACON_ACTIVATE, 3f, 1f);
                    return true;
                }));

        r.add(Power.active("forest", "Grow Forest", Material.OAK_SAPLING, WORLD, 15,
                "A forest springs up from the ground.", p -> {
                    Location t = Fx.targetLoc(p, 100);
                    TreeType[] types = {TreeType.TREE, TreeType.BIG_TREE, TreeType.BIRCH, TreeType.TALL_BIRCH, TreeType.REDWOOD, TreeType.CHERRY, TreeType.ACACIA};
                    Fx.repeat(12, 3, i -> {
                        Location l = Fx.ground(Fx.randomAround(t, 14));
                        l.getWorld().generateTree(l, types[Fx.rng().nextInt(types.length)]);
                        l.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, l, 20, 1, 2, 1, 0);
                    });
                    return true;
                }));

        r.add(Power.active("bloom", "Bloom", Material.BONE_MEAL, WORLD, 6,
                "Flowers and grass burst to life all around you.", p -> {
                    for (Block b : Fx.surface(p.getLocation(), 14)) {
                        if (b.getType() == Material.GRASS_BLOCK && Fx.rng().nextInt(3) == 0) b.applyBoneMeal(BlockFace.UP);
                    }
                    p.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, p.getLocation(), 200, 10, 1, 10, 0);
                    Fx.sound(p.getLocation(), Sound.ITEM_BONE_MEAL_USE, 2f, 1f);
                    return true;
                }));

        r.add(Power.active("desertify", "Desertify", Material.SAND, WORLD, 15,
                "Turn the land around you into desert.", p -> {
                    for (Block b : Fx.surface(p.getLocation(), 16)) {
                        Material m = b.getType();
                        if (b.isReplaceable() && !b.isLiquid() && !m.isAir()) { b.setType(Material.AIR, false); b = b.getRelative(BlockFace.DOWN); m = b.getType(); }
                        if (m == Material.GRASS_BLOCK || m == Material.DIRT || m == Material.PODZOL || m == Material.MYCELIUM
                                || m == Material.COARSE_DIRT || m == Material.ROOTED_DIRT || m == Material.MOSS_BLOCK) {
                            b.setType(Material.SAND, false);
                            if (Fx.rng().nextInt(25) == 0 && b.getRelative(BlockFace.UP).getType().isAir()) b.getRelative(BlockFace.UP).setType(Material.DEAD_BUSH, false);
                        }
                    }
                    p.getWorld().spawnParticle(Particle.BLOCK, p.getLocation(), 200, 10, 1, 10, 0, Material.SAND.createBlockData());
                    return true;
                }));

        r.add(Power.active("midas_touch", "Midas Touch", Material.GOLD_BLOCK, WORLD, 12,
                "Turn everything where you look into gold (for 20 seconds).", p -> {
                    Block t = Fx.targetBlock(p, 80);
                    if (t == null) return false;
                    for (Block b : Fx.sphere(t.getLocation(), 4, false)) {
                        if (b.getType().isSolid() && Fx.breakable(b)) OmnipotencePlugin.get().tempBlocks().set(b, Material.GOLD_BLOCK, 20);
                    }
                    Fx.sound(t.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 3f, 0.6f);
                    t.getWorld().spawnParticle(Particle.WAX_ON, t.getLocation(), 80, 3, 3, 3, 0.5);
                    return true;
                }));

        r.add(Power.active("lava_lake", "Lake of Fire", Material.LAVA_BUCKET, WORLD, 15,
                "Turn the ground into a lake of lava (for 12 seconds).", p -> {
                    Location t = Fx.ground(Fx.targetLoc(p, 80));
                    for (Block b : Fx.surface(t, 6)) {
                        if (!Fx.breakable(b) && !b.getType().isAir()) continue;
                        OmnipotencePlugin.get().tempBlocks().set(b, Material.LAVA, 12);
                        Block below = b.getRelative(BlockFace.DOWN);
                        if (Fx.breakable(below)) OmnipotencePlugin.get().tempBlocks().set(below, Material.LAVA, 12);
                    }
                    Fx.sound(t, Sound.BLOCK_LAVA_POP, 3f, 0.6f);
                    return true;
                }));
    }
}
