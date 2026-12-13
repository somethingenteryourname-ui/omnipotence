package me.omnipotence.power;

import me.omnipotence.Fx;
import me.omnipotence.OmnipotencePlugin;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

/** Toggleable passive powers. Many are handled in GameListener (they react to events). */
final class PassivePowers {

    private PassivePowers() {}

    static void attr(Player p, Attribute a, String key, double amount) {
        AttributeInstance ai = p.getAttribute(a);
        if (ai == null) return;
        NamespacedKey k = new NamespacedKey(OmnipotencePlugin.get(), key);
        ai.removeModifier(k);
        ai.addModifier(new AttributeModifier(k, amount, AttributeModifier.Operation.ADD_NUMBER));
    }

    static void unattr(Player p, Attribute a, String key) {
        AttributeInstance ai = p.getAttribute(a);
        if (ai == null) return;
        ai.removeModifier(new NamespacedKey(OmnipotencePlugin.get(), key));
    }

    private static Power potion(String id, String name, Material icon, String desc, PotionEffectType type, int amp) {
        return Power.passive(id, name, icon, desc)
                .tick(40, (p, t) -> Fx.quietEffect(p, type, 400, amp))
                .disable(p -> p.removePotionEffect(type));
    }

    static void register(PowerRegistry r) {
        r.add(Power.passive("invincibility", "Invincibility", Material.TOTEM_OF_UNDYING,
                "Nothing can hurt you... except the Omnipotent Killer.")
                .tick(10, (p, t) -> { p.setFireTicks(0); p.setFreezeTicks(0); }));

        r.add(Power.passive("flight", "Flight", Material.ELYTRA, "Fly freely like creative mode.")
                .enable(p -> p.setAllowFlight(true))
                .tick(20, (p, t) -> { if (!p.getAllowFlight()) p.setAllowFlight(true); })
                .disable(p -> {
                    if (p.getGameMode() == GameMode.SURVIVAL || p.getGameMode() == GameMode.ADVENTURE) {
                        p.setFlying(false);
                        p.setAllowFlight(false);
                    }
                }));

        r.add(Power.passive("super_speed", "Super Speed", Material.SUGAR, "Run three times faster.")
                .enable(p -> { attr(p, Attribute.MOVEMENT_SPEED, "omni_speed", 0.2); p.setFlySpeed(0.25f); })
                .disable(p -> { unattr(p, Attribute.MOVEMENT_SPEED, "omni_speed"); p.setFlySpeed(0.1f); }));

        r.add(Power.passive("super_jump", "Super Jump", Material.RABBIT_FOOT, "Leap over buildings.")
                .enable(p -> { attr(p, Attribute.JUMP_STRENGTH, "omni_jump", 0.9); attr(p, Attribute.SAFE_FALL_DISTANCE, "omni_jump_fall", 60); })
                .disable(p -> { unattr(p, Attribute.JUMP_STRENGTH, "omni_jump"); unattr(p, Attribute.SAFE_FALL_DISTANCE, "omni_jump_fall"); }));

        r.add(Power.passive("strength", "Godly Strength", Material.NETHERITE_SWORD, "Your hits deal +20 damage.")
                .enable(p -> attr(p, Attribute.ATTACK_DAMAGE, "omni_strength", 20))
                .disable(p -> unattr(p, Attribute.ATTACK_DAMAGE, "omni_strength")));

        r.add(Power.passive("giant", "Titan Form", Material.IRON_GOLEM_SPAWN_EGG, "Grow to three times your size.")
                .enable(p -> { attr(p, Attribute.SCALE, "omni_scale", 2.0); attr(p, Attribute.BLOCK_INTERACTION_RANGE, "omni_giant_reach", 6); attr(p, Attribute.ENTITY_INTERACTION_RANGE, "omni_giant_reach", 5); attr(p, Attribute.STEP_HEIGHT, "omni_giant_step", 2); })
                .disable(p -> { unattr(p, Attribute.SCALE, "omni_scale"); unattr(p, Attribute.BLOCK_INTERACTION_RANGE, "omni_giant_reach"); unattr(p, Attribute.ENTITY_INTERACTION_RANGE, "omni_giant_reach"); unattr(p, Attribute.STEP_HEIGHT, "omni_giant_step"); }));

        r.add(Power.passive("tiny", "Ant Form", Material.SPIDER_EYE, "Shrink to the size of a bug.")
                .enable(p -> attr(p, Attribute.SCALE, "omni_tiny", -0.75))
                .disable(p -> unattr(p, Attribute.SCALE, "omni_tiny")));

        r.add(Power.passive("long_reach", "Long Reach", Material.FISHING_ROD, "Reach blocks and mobs 20 blocks away.")
                .enable(p -> { attr(p, Attribute.BLOCK_INTERACTION_RANGE, "omni_reach", 20); attr(p, Attribute.ENTITY_INTERACTION_RANGE, "omni_reach", 15); })
                .disable(p -> { unattr(p, Attribute.BLOCK_INTERACTION_RANGE, "omni_reach"); unattr(p, Attribute.ENTITY_INTERACTION_RANGE, "omni_reach"); }));

        r.add(potion("night_vision", "All-Seeing Eyes", Material.ENDER_EYE, "Permanent night vision.", PotionEffectType.NIGHT_VISION, 0));

        r.add(Power.passive("water_god", "Lord of the Seas", Material.HEART_OF_THE_SEA, "Breathe and swim fast underwater.")
                .tick(40, (p, t) -> {
                    Fx.quietEffect(p, PotionEffectType.WATER_BREATHING, 400, 0);
                    Fx.quietEffect(p, PotionEffectType.DOLPHINS_GRACE, 400, 1);
                    Fx.quietEffect(p, PotionEffectType.CONDUIT_POWER, 400, 0);
                })
                .disable(p -> {
                    p.removePotionEffect(PotionEffectType.WATER_BREATHING);
                    p.removePotionEffect(PotionEffectType.DOLPHINS_GRACE);
                    p.removePotionEffect(PotionEffectType.CONDUIT_POWER);
                }));

        r.add(Power.passive("fire_lord", "Fire Lord", Material.BLAZE_ROD, "Immune to fire and lava, wreathed in flames.")
                .tick(5, (p, t) -> {
                    Fx.quietEffect(p, PotionEffectType.FIRE_RESISTANCE, 400, 0);
                    p.getWorld().spawnParticle(Particle.FLAME, p.getLocation().add(0, 1, 0), 3, 0.3, 0.6, 0.3, 0.01);
                })
                .disable(p -> p.removePotionEffect(PotionEffectType.FIRE_RESISTANCE)));

        r.add(Power.passive("regeneration", "Divine Regeneration", Material.GOLDEN_APPLE, "Heal rapidly all the time.")
                .tick(10, (p, t) -> {
                    if (OmnipotencePlugin.get().powers().isWounded(p)) return;
                    AttributeInstance max = p.getAttribute(Attribute.MAX_HEALTH);
                    double m = max == null ? 20 : max.getValue();
                    p.setHealth(Math.min(m, p.getHealth() + 2));
                }));

        r.add(Power.passive("never_hungry", "Endless Feast", Material.COOKED_BEEF, "Never get hungry.")
                .tick(20, (p, t) -> { p.setFoodLevel(20); p.setSaturation(20f); }));

        r.add(Power.passive("instant_mine", "Instant Mining", Material.NETHERITE_PICKAXE, "Break blocks almost instantly.")
                .enable(p -> attr(p, Attribute.BLOCK_BREAK_SPEED, "omni_mine", 30))
                .tick(40, (p, t) -> Fx.quietEffect(p, PotionEffectType.HASTE, 400, 4))
                .disable(p -> { unattr(p, Attribute.BLOCK_BREAK_SPEED, "omni_mine"); p.removePotionEffect(PotionEffectType.HASTE); }));

        r.add(Power.passive("auto_smelt", "Molten Touch", Material.FURNACE, "Ores and sand drop already smelted."));
        r.add(Power.passive("vein_miner", "Vein Miner", Material.IRON_PICKAXE, "Mine a whole ore vein or tree at once."));

        r.add(Power.passive("magnet", "Item Magnet", Material.LODESTONE, "Items and XP fly to you from 15 blocks.")
                .tick(4, (p, t) -> {
                    Location c = p.getLocation().add(0, 1, 0);
                    for (Entity e : p.getNearbyEntities(15, 15, 15)) {
                        if (e instanceof Item || e instanceof ExperienceOrb) Fx.pull(e, c, 0.9);
                    }
                }));

        r.add(Power.passive("lava_walker", "Lava Walker", Material.MAGMA_BLOCK, "Lava turns solid under your feet.")
                .tick(2, (p, t) -> {
                    Block under = p.getLocation().subtract(0, 1, 0).getBlock();
                    for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
                        Block b = under.getRelative(x, 0, z);
                        if (b.getType() == Material.LAVA) OmnipotencePlugin.get().tempBlocks().set(b, Material.OBSIDIAN, 8);
                    }
                }));

        r.add(Power.passive("frost_walker", "Frost Walker", Material.BLUE_ICE, "Water freezes under your feet.")
                .tick(2, (p, t) -> {
                    Block under = p.getLocation().subtract(0, 1, 0).getBlock();
                    for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
                        Block b = under.getRelative(x, 0, z);
                        if (b.getType() == Material.WATER && b.getRelative(0, 1, 0).getType().isAir())
                            OmnipotencePlugin.get().tempBlocks().set(b, Material.PACKED_ICE, 12);
                    }
                }));

        r.add(Power.passive("rainbow_aura", "Rainbow Aura", Material.PRISMARINE_CRYSTALS, "A shimmering rainbow surrounds you.")
                .tick(2, (p, t) -> {
                    double a = t * 0.25;
                    for (int i = 0; i < 3; i++) {
                        double ang = a + i * Math.PI * 2 / 3;
                        Location l = p.getLocation().add(Math.cos(ang) * 1.1, 0.2 + (t % 40) / 20.0, Math.sin(ang) * 1.1);
                        Fx.dust(l, Fx.rainbow(t / 40.0 + i / 3.0), 1.4f, 1, 0);
                    }
                }));

        r.add(Power.passive("storm_aura", "Storm Aura", Material.LIGHTNING_ROD, "Lightning strikes hostile mobs near you.")
                .tick(60, (p, t) -> {
                    for (LivingEntity e : Fx.nearby(p.getLocation(), 15, p)) {
                        if (e instanceof Monster) { Fx.lightning(e.getLocation(), p); break; }
                    }
                }));

        r.add(Power.passive("thorns_aura", "Divine Thorns", Material.CACTUS, "Anyone who hits you takes the damage back."));
        r.add(Power.passive("life_steal", "Life Steal", Material.REDSTONE, "Your hits heal you."));
        r.add(Power.passive("explosive_fists", "Explosive Fists", Material.FIRE_CHARGE, "Your punches explode."));
        r.add(Power.passive("knockback_fists", "Hurricane Fists", Material.PISTON, "Your punches launch targets."));
        r.add(Power.passive("flame_fists", "Flame Fists", Material.BLAZE_POWDER, "Your punches set targets on fire."));
        r.add(Power.passive("frost_fists", "Frost Fists", Material.SNOWBALL, "Your punches freeze targets."));
        r.add(Power.passive("lightning_fists", "Thunder Fists", Material.TRIDENT, "Your punches call lightning."));
        r.add(Power.passive("wither_fists", "Wither Touch", Material.WITHER_ROSE, "Your punches wither targets."));
        r.add(Power.passive("mob_ward", "Mob Ward", Material.ZOMBIE_HEAD, "Hostile mobs ignore you completely."));

        r.add(Power.passive("repulsion_field", "Repulsion Field", Material.SHIELD, "Arrows and projectiles bounce off you.")
                .tick(1, (p, t) -> {
                    for (Entity e : p.getNearbyEntities(4, 4, 4)) {
                        if (e instanceof Projectile pr && !p.equals(pr.getShooter())) {
                            Vector away = e.getLocation().toVector().subtract(p.getLocation().toVector());
                            if (away.lengthSquared() < 0.01) continue;
                            e.setVelocity(away.normalize().multiply(1.5));
                            if (t % 4 == 0) p.getWorld().spawnParticle(Particle.ENCHANTED_HIT, e.getLocation(), 5, 0.2, 0.2, 0.2, 0);
                        }
                    }
                }));

        r.add(potion("invisibility", "Invisibility", Material.GLASS, "Become invisible.", PotionEffectType.INVISIBILITY, 0));

        r.add(Power.passive("omniscience", "Omniscience", Material.SPYGLASS, "Every creature within 60 blocks glows.")
                .tick(20, (p, t) -> {
                    for (LivingEntity e : Fx.nearby(p.getLocation(), 60, p)) Fx.quietEffect(e, PotionEffectType.GLOWING, 30, 0);
                }));

        r.add(Power.passive("time_aura", "Time Dilation", Material.CLOCK, "Enemies near you move in slow motion.")
                .tick(10, (p, t) -> {
                    for (LivingEntity e : Fx.nearby(p.getLocation(), 10, p)) {
                        if (e instanceof Player || e instanceof Monster) {
                            Fx.quietEffect(e, PotionEffectType.SLOWNESS, 30, 3);
                            Fx.quietEffect(e, PotionEffectType.MINING_FATIGUE, 30, 1);
                        }
                    }
                    Fx.ring(p.getLocation(), 10, Particle.ENCHANT, 24);
                }));

        r.add(Power.passive("benevolence", "Benevolence", Material.POPPY, "Players and pets near you slowly heal.")
                .tick(40, (p, t) -> {
                    for (LivingEntity e : Fx.nearby(p.getLocation(), 8, p)) {
                        if (e instanceof Monster) continue;
                        AttributeInstance max = e.getAttribute(Attribute.MAX_HEALTH);
                        if (max != null) e.setHealth(Math.min(max.getValue(), e.getHealth() + 2));
                        e.getWorld().spawnParticle(Particle.HEART, e.getLocation().add(0, 2, 0), 1);
                    }
                }));

        r.add(Power.passive("rebirth", "Rebirth", Material.ENCHANTED_GOLDEN_APPLE, "Cheat death once a minute (when not invincible)."));
        r.add(Power.passive("eternal_possessions", "Eternal Possessions", Material.ENDER_CHEST, "Keep your items and XP when you die."));
        r.add(Power.passive("meteor_landing", "Meteor Landing", Material.ANVIL, "Landing from a big fall creates a shockwave."));

        r.add(Power.passive("comet_trail", "Comet Trail", Material.FIREWORK_ROCKET, "Leave a blazing trail while flying.")
                .tick(1, (p, t) -> {
                    if (!p.isFlying() && !p.isGliding()) return;
                    Location l = p.getLocation().add(0, 0.5, 0);
                    p.getWorld().spawnParticle(Particle.FIREWORK, l, 2, 0.1, 0.1, 0.1, 0.01);
                    Fx.dust(l, Fx.rainbow(t / 30.0), 1.6f, 2, 0.15);
                }));

        r.add(Power.passive("soul_harvest", "Soul Harvest", Material.SOUL_LANTERN, "Kills give you absorption hearts and XP."));

        r.add(Power.passive("wall_phase", "Phase Shift", Material.PHANTOM_MEMBRANE, "Sneak against a wall to walk through it.")
                .tick(4, (p, t) -> {
                    if (!p.isSneaking()) return;
                    Vector d = p.getLocation().getDirection().setY(0);
                    if (d.lengthSquared() < 0.01) return;
                    d.normalize();
                    Location front = p.getLocation().add(d.clone().multiply(0.8));
                    if (!front.getBlock().getType().isSolid() && !front.clone().add(0, 1, 0).getBlock().getType().isSolid()) return;
                    for (int i = 2; i <= 8; i++) {
                        Location dest = p.getLocation().add(d.clone().multiply(i));
                        if (!dest.getBlock().getType().isSolid() && !dest.clone().add(0, 1, 0).getBlock().getType().isSolid()) {
                            p.getWorld().spawnParticle(Particle.PORTAL, p.getLocation().add(0, 1, 0), 30, 0.3, 0.6, 0.3, 0.5);
                            p.teleport(dest.setDirection(p.getLocation().getDirection()));
                            return;
                        }
                    }
                }));
    }
}
