package me.omnipotence.power;

import me.omnipotence.Fx;
import me.omnipotence.OmnipotencePlugin;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.Animals;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import static me.omnipotence.power.FormPowers.attr;
import static me.omnipotence.power.FormPowers.unattr;

/**
 * The Abilities page: handy always-on gifts (mining, survival, movement...).
 * Several of them react to events and live in AbilityListener.
 */
final class AbilityPowers {

    private AbilityPowers() {}

    private static Power potion(String id, String name, Material icon, String desc, PotionEffectType type, int amp) {
        return Power.ability(id, name, icon, desc)
                .tick(40, (p, t) -> Fx.quietEffect(p, type, 400, amp))
                .disable(p -> p.removePotionEffect(type));
    }

    static void register(PowerRegistry r) {
        // ---- mining & gathering ----
        r.add(Power.ability("auto_smelt", "Molten Touch", Material.FURNACE, "Ores, sand and logs drop already smelted."));
        r.add(Power.ability("vein_miner", "Vein Miner", Material.IRON_PICKAXE, "Mine one ore and the whole vein breaks."));
        r.add(Power.ability("tree_feller", "Tree Feller", Material.GOLDEN_AXE, "Chop one log and the whole tree comes down."));
        r.add(Power.ability("instant_mine", "Instant Mining", Material.NETHERITE_PICKAXE, "Break almost any block instantly.")
                .enable(p -> attr(p, Attribute.BLOCK_BREAK_SPEED, "omni_mine", 30))
                .tick(40, (p, t) -> Fx.quietEffect(p, PotionEffectType.HASTE, 400, 4))
                .disable(p -> { unattr(p, Attribute.BLOCK_BREAK_SPEED, "omni_mine"); p.removePotionEffect(PotionEffectType.HASTE); }));
        r.add(Power.ability("item_magnet", "Item Magnet", Material.LODESTONE, "Items and XP fly to you from 15 blocks away.")
                .tick(4, (p, t) -> {
                    Location c = p.getLocation().add(0, 1, 0);
                    for (Entity e : p.getNearbyEntities(15, 15, 15)) if (e instanceof Item || e instanceof ExperienceOrb) Fx.pull(e, c, 0.9);
                }));
        r.add(Power.ability("lucky_loot", "Fortune's Favor", Material.EMERALD, "Mobs and ores drop double loot."));
        r.add(Power.ability("xp_boost", "Wisdom", Material.EXPERIENCE_BOTTLE, "Gain triple experience from everything."));
        r.add(Power.ability("auto_replant", "Green Thumb", Material.WHEAT_SEEDS, "Harvested crops replant themselves."));
        r.add(Power.ability("crop_aura", "Harvest Aura", Material.BONE_MEAL, "Crops near you grow incredibly fast.")
                .tick(20, (p, t) -> {
                    Location c = p.getLocation();
                    for (int i = 0; i < 40; i++) {
                        Block b = c.clone().add(Fx.rng().nextInt(-8, 9), Fx.rng().nextInt(-2, 3), Fx.rng().nextInt(-8, 9)).getBlock();
                        if (b.getBlockData() instanceof Ageable a && a.getAge() < a.getMaximumAge()) {
                            a.setAge(a.getAge() + 1);
                            b.setBlockData(a);
                            b.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, b.getLocation().add(0.5, 0.5, 0.5), 3, 0.2, 0.2, 0.2, 0);
                        }
                    }
                }));
        r.add(Power.ability("long_reach", "Long Reach", Material.FISHING_ROD, "Reach blocks and mobs from 20 blocks away.")
                .enable(p -> { attr(p, Attribute.BLOCK_INTERACTION_RANGE, "omni_reach", 20); attr(p, Attribute.ENTITY_INTERACTION_RANGE, "omni_reach", 15); })
                .disable(p -> { unattr(p, Attribute.BLOCK_INTERACTION_RANGE, "omni_reach"); unattr(p, Attribute.ENTITY_INTERACTION_RANGE, "omni_reach"); }));

        // ---- survival ----
        r.add(Power.ability("never_hungry", "Endless Feast", Material.COOKED_BEEF, "Never get hungry.")
                .tick(20, (p, t) -> { p.setFoodLevel(20); p.setSaturation(20f); }));
        r.add(Power.ability("keep_inventory", "Eternal Possessions", Material.ENDER_CHEST, "Keep your items and XP when you die."));
        r.add(Power.ability("no_fall", "Featherfall", Material.FEATHER, "You never take fall damage."));
        r.add(potion("night_vision", "Night Sight", Material.GLOW_INK_SAC, "See clearly in total darkness.", PotionEffectType.NIGHT_VISION, 0));
        r.add(Power.ability("water_lung", "Gills", Material.PRISMARINE_SHARD, "Breathe and see underwater.")
                .tick(40, (p, t) -> { Fx.quietEffect(p, PotionEffectType.WATER_BREATHING, 400, 0); Fx.quietEffect(p, PotionEffectType.CONDUIT_POWER, 400, 0); })
                .disable(p -> { p.removePotionEffect(PotionEffectType.WATER_BREATHING); p.removePotionEffect(PotionEffectType.CONDUIT_POWER); }));
        r.add(potion("fire_skin", "Fireproof", Material.MAGMA_CREAM, "Immune to fire and lava.", PotionEffectType.FIRE_RESISTANCE, 0));
        r.add(Power.ability("mob_ward", "Mob Ward", Material.ZOMBIE_HEAD, "Hostile mobs ignore you completely."));
        r.add(Power.ability("auto_repair", "Self-Repair", Material.ANVIL, "Your tools and armor slowly fix themselves.")
                .tick(40, (p, t) -> {
                    for (ItemStack it : p.getInventory().getContents()) {
                        if (it == null || !it.hasItemMeta()) continue;
                        ItemMeta m = it.getItemMeta();
                        if (m instanceof Damageable d && d.hasDamage()) { d.setDamage(Math.max(0, d.getDamage() - 3)); it.setItemMeta(m); }
                    }
                }));
        r.add(Power.ability("unshakable", "Unshakable", Material.OBSIDIAN, "Nothing can knock you back.")
                .enable(p -> attr(p, Attribute.KNOCKBACK_RESISTANCE, "omni_unshake", 1))
                .disable(p -> unattr(p, Attribute.KNOCKBACK_RESISTANCE, "omni_unshake")));
        r.add(Power.ability("vitality", "Vitality", Material.GOLDEN_APPLE, "Ten extra hearts of health.")
                .enable(p -> attr(p, Attribute.MAX_HEALTH, "omni_vital", 20))
                .disable(p -> unattr(p, Attribute.MAX_HEALTH, "omni_vital")));

        // ---- movement ----
        r.add(Power.ability("double_jump", "Double Jump", Material.SLIME_BALL, "Press jump in mid-air to leap again. No fall damage.")
                .disable(p -> {
                    if (survivalLike(p) && !OmnipotencePlugin.get().powers().has(p, "flight")) { p.setFlying(false); p.setAllowFlight(false); }
                }));
        r.add(Power.ability("wall_climb", "Spider Climb", Material.COBWEB, "Walk straight up walls like a spider.")
                .tick(1, (p, t) -> {
                    if (p.isFlying() || p.isSneaking()) return;
                    Vector d = p.getLocation().getDirection().setY(0);
                    if (d.lengthSquared() < 0.01) return;
                    Block front = p.getLocation().add(d.normalize().multiply(0.6)).add(0, 0.5, 0).getBlock();
                    if (front.getType().isSolid() && p.getVelocity().clone().setY(0).lengthSquared() < 0.02) {
                        p.setVelocity(new Vector(p.getVelocity().getX(), 0.25, p.getVelocity().getZ()));
                        p.setFallDistance(0);
                    }
                }));
        r.add(Power.ability("step_up", "Step Up", Material.OAK_STAIRS, "Walk up full blocks without jumping.")
                .enable(p -> attr(p, Attribute.STEP_HEIGHT, "omni_step", 0.5))
                .disable(p -> unattr(p, Attribute.STEP_HEIGHT, "omni_step")));
        r.add(Power.ability("swift", "Swiftness", Material.SUGAR, "Move noticeably faster.")
                .enable(p -> attr(p, Attribute.MOVEMENT_SPEED, "omni_swift", 0.06))
                .disable(p -> unattr(p, Attribute.MOVEMENT_SPEED, "omni_swift")));
        r.add(Power.ability("water_walk", "Water Walking", Material.LILY_PAD, "Walk on top of water and lava.")
                .tick(1, (p, t) -> {
                    if (p.isSneaking() || p.isFlying()) return;
                    Block under = p.getLocation().subtract(0, 0.1, 0).getBlock();
                    if (under.isLiquid() && !p.getEyeLocation().getBlock().isLiquid()) {
                        if (p.getVelocity().getY() < 0) p.setVelocity(p.getVelocity().setY(0));
                        p.setFallDistance(0);
                        if (p.getLocation().getY() < under.getY() + 1) p.teleport(p.getLocation().add(0, under.getY() + 1 - p.getLocation().getY(), 0));
                    }
                }));
        r.add(Power.ability("pet_bond", "Beast Friend", Material.LEAD, "Animals near you follow you and stay calm.")
                .tick(20, (p, t) -> {
                    for (Entity e : p.getNearbyEntities(12, 6, 12)) {
                        if (e instanceof Animals a && a.getLocation().distanceSquared(p.getLocation()) > 9) a.getPathfinder().moveTo(p.getLocation(), 1.2);
                    }
                }));
        r.add(Power.ability("creative_fly_speed", "Wind Rider", Material.PHANTOM_MEMBRANE, "Fly and glide much faster.")
                .enable(p -> p.setFlySpeed(0.2f))
                .tick(5, (p, t) -> { if (p.isGliding()) p.setVelocity(p.getVelocity().add(p.getLocation().getDirection().multiply(0.05))); })
                .disable(p -> p.setFlySpeed(0.1f)));
    }

    static boolean survivalLike(Player p) {
        return p.getGameMode() == GameMode.SURVIVAL || p.getGameMode() == GameMode.ADVENTURE;
    }
}
