package me.omnipotence.power;

import me.omnipotence.Fx;
import me.omnipotence.OmnipotencePlugin;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

/**
 * Forms: transformations you switch on and off. Each one changes what you ARE,
 * not just a small perk. Some of their effects live in GameListener (they react to hits).
 */
final class FormPowers {

    private FormPowers() {}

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

    private static boolean enemy(LivingEntity e) {
        return !(e instanceof Player pl) || pl.getGameMode() == GameMode.SURVIVAL || pl.getGameMode() == GameMode.ADVENTURE;
    }

    static void register(PowerRegistry r) {

        r.add(Power.form("invincibility", "Divine Aegis", Material.TOTEM_OF_UNDYING,
                "Nothing can hurt you. Only the Omnipotent Killer can break through.")
                .tick(10, (p, t) -> { p.setFireTicks(0); p.setFreezeTicks(0); }));

        r.add(Power.form("flight", "Wings of God", Material.ELYTRA,
                "Grow wings and fly freely.")
                .enable(p -> p.setAllowFlight(true))
                .tick(20, (p, t) -> { if (!p.getAllowFlight()) p.setAllowFlight(true); })
                .disable(p -> {
                    if (p.getGameMode() == GameMode.SURVIVAL || p.getGameMode() == GameMode.ADVENTURE) {
                        p.setFlying(false);
                        p.setAllowFlight(false);
                    }
                }));

        r.add(Power.form("titan_form", "Titan Form", Material.IRON_GOLEM_SPAWN_EGG,
                "Grow 3x taller with crushing strength. Landing from a jump makes a shockwave.")
                .enable(p -> {
                    attr(p, Attribute.SCALE, "omni_titan", 2.0);
                    attr(p, Attribute.ATTACK_DAMAGE, "omni_titan", 14);
                    attr(p, Attribute.BLOCK_INTERACTION_RANGE, "omni_titan", 6);
                    attr(p, Attribute.ENTITY_INTERACTION_RANGE, "omni_titan", 5);
                    attr(p, Attribute.STEP_HEIGHT, "omni_titan", 2);
                    attr(p, Attribute.KNOCKBACK_RESISTANCE, "omni_titan", 1);
                    Fx.sound(p.getLocation(), Sound.ENTITY_RAVAGER_ROAR, 2f, 0.6f);
                })
                .disable(p -> {
                    for (Attribute a : new Attribute[]{Attribute.SCALE, Attribute.ATTACK_DAMAGE, Attribute.BLOCK_INTERACTION_RANGE,
                            Attribute.ENTITY_INTERACTION_RANGE, Attribute.STEP_HEIGHT, Attribute.KNOCKBACK_RESISTANCE}) unattr(p, a, "omni_titan");
                })
                .tick(10, (p, t) -> {
                    if (p.isOnGround() && p.getVelocity().lengthSquared() > 0.01 && t % 20 == 0)
                        p.getWorld().spawnParticle(Particle.BLOCK, p.getLocation(), 20, 0.8, 0.1, 0.8, 0,
                                p.getLocation().subtract(0, 1, 0).getBlock().getBlockData());
                }));

        r.add(Power.form("ant_form", "Ant Form", Material.SPIDER_EYE,
                "Shrink to the size of a bug and move like one.")
                .enable(p -> { attr(p, Attribute.SCALE, "omni_ant", -0.8); attr(p, Attribute.MOVEMENT_SPEED, "omni_ant", 0.05); })
                .disable(p -> { unattr(p, Attribute.SCALE, "omni_ant"); unattr(p, Attribute.MOVEMENT_SPEED, "omni_ant"); }));

        r.add(Power.form("speedster_form", "Speedster", Material.SUGAR,
                "Move at blinding speed, leap over buildings and leave lightning afterimages.")
                .enable(p -> {
                    attr(p, Attribute.MOVEMENT_SPEED, "omni_speed", 0.22);
                    attr(p, Attribute.JUMP_STRENGTH, "omni_speed", 0.7);
                    attr(p, Attribute.SAFE_FALL_DISTANCE, "omni_speed", 60);
                    p.setFlySpeed(0.3f);
                })
                .disable(p -> {
                    unattr(p, Attribute.MOVEMENT_SPEED, "omni_speed");
                    unattr(p, Attribute.JUMP_STRENGTH, "omni_speed");
                    unattr(p, Attribute.SAFE_FALL_DISTANCE, "omni_speed");
                    p.setFlySpeed(0.1f);
                })
                .tick(1, (p, t) -> {
                    if (p.getVelocity().clone().setY(0).lengthSquared() < 0.02 && !p.isFlying()) return;
                    Location l = p.getLocation().add(0, 1, 0);
                    p.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, l, 3, 0.2, 0.5, 0.2, 0.05);
                    Fx.dust(l, Color.fromRGB(255, 220, 60), 1.3f, 2, 0.3);
                }));

        r.add(Power.form("inferno_form", "Inferno Form", Material.BLAZE_POWDER,
                "Become living fire: burn everything near you, walk on lava, punches explode in flames.")
                .tick(5, (p, t) -> {
                    Fx.quietEffect(p, PotionEffectType.FIRE_RESISTANCE, 100, 0);
                    p.getWorld().spawnParticle(Particle.FLAME, p.getLocation().add(0, 1, 0), 8, 0.4, 0.8, 0.4, 0.02);
                    if (t % 20 == 0) for (LivingEntity e : Fx.nearby(p.getLocation(), 4, p)) if (enemy(e)) e.setFireTicks(60);
                    Block under = p.getLocation().subtract(0, 1, 0).getBlock();
                    for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
                        Block b = under.getRelative(x, 0, z);
                        if (b.getType() == Material.LAVA) OmnipotencePlugin.get().tempBlocks().set(b, Material.MAGMA_BLOCK, 6);
                    }
                })
                .disable(p -> p.removePotionEffect(PotionEffectType.FIRE_RESISTANCE)));

        r.add(Power.form("storm_form", "Storm Form", Material.LIGHTNING_ROD,
                "Crackle with lightning: bolts strike enemies near you and your punches call thunder.")
                .tick(2, (p, t) -> {
                    p.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, p.getLocation().add(0, 1, 0), 4, 0.4, 0.8, 0.4, 0.1);
                    if (t % 50 != 0) return;
                    LivingEntity best = null;
                    double bd = 16;
                    for (LivingEntity e : Fx.nearby(p.getLocation(), 16, p)) {
                        double d = e.getLocation().distance(p.getLocation());
                        if (enemy(e) && d < bd) { bd = d; best = e; }
                    }
                    if (best != null) Fx.lightning(best.getLocation(), p);
                }));

        r.add(Power.form("frost_form", "Frost Form", Material.BLUE_ICE,
                "An aura of deep cold: enemies near you freeze, water turns to ice under you, punches freeze solid.")
                .tick(5, (p, t) -> {
                    p.getWorld().spawnParticle(Particle.SNOWFLAKE, p.getLocation().add(0, 1, 0), 6, 0.6, 0.8, 0.6, 0.01);
                    if (t % 20 == 0) for (LivingEntity e : Fx.nearby(p.getLocation(), 7, p)) {
                        if (!enemy(e)) continue;
                        e.setFreezeTicks(Math.min(e.getMaxFreezeTicks() + 60, e.getFreezeTicks() + 40));
                        Fx.quietEffect(e, PotionEffectType.SLOWNESS, 40, 1);
                    }
                    Block under = p.getLocation().subtract(0, 1, 0).getBlock();
                    for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
                        Block b = under.getRelative(x, 0, z);
                        if (b.getType() == Material.WATER && b.getRelative(0, 1, 0).getType().isAir())
                            OmnipotencePlugin.get().tempBlocks().set(b, Material.PACKED_ICE, 12);
                    }
                }));

        r.add(Power.form("shadow_form", "Shadow Form", Material.BLACK_DYE,
                "Melt into shadow: invisible, darkness clouds anyone near you, sneak into walls to pass through them.")
                .tick(4, (p, t) -> {
                    Fx.quietEffect(p, PotionEffectType.INVISIBILITY, 60, 0);
                    if (t % 20 == 0) for (LivingEntity e : Fx.nearby(p.getLocation(), 10, p)) if (e instanceof Player) Fx.quietEffect(e, PotionEffectType.DARKNESS, 60, 0);
                    p.getWorld().spawnParticle(Particle.SQUID_INK, p.getLocation().add(0, 0.2, 0), 2, 0.3, 0.1, 0.3, 0);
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
                })
                .disable(p -> p.removePotionEffect(PotionEffectType.INVISIBILITY)));

        r.add(Power.form("wither_form", "Wither Form", Material.WITHER_SKELETON_SKULL,
                "Rot everything around you. Your punches drain life, and kills feed you their souls.")
                .tick(10, (p, t) -> {
                    p.getWorld().spawnParticle(Particle.SMOKE, p.getLocation().add(0, 1, 0), 10, 0.5, 0.8, 0.5, 0.01);
                    if (t % 40 == 0) for (LivingEntity e : Fx.nearby(p.getLocation(), 6, p)) if (enemy(e)) Fx.quietEffect(e, PotionEffectType.WITHER, 60, 1);
                }));

        r.add(Power.form("phoenix_form", "Phoenix Form", Material.ENCHANTED_GOLDEN_APPLE,
                "Heal constantly, and once a minute rise again from a killing blow in a burst of fire.")
                .tick(10, (p, t) -> {
                    if (OmnipotencePlugin.get().powers().isWounded(p)) return;
                    AttributeInstance max = p.getAttribute(Attribute.MAX_HEALTH);
                    p.setHealth(Math.min(max == null ? 20 : max.getValue(), p.getHealth() + 2));
                    if (t % 20 == 0) p.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, p.getLocation().add(0, 1.2, 0), 6, 0.4, 0.4, 0.4, 0.01);
                }));

        r.add(Power.form("time_field", "Time Dilation Field", Material.CLOCK,
                "Time crawls around you: creatures and projectiles near you move in slow motion.")
                .tick(5, (p, t) -> {
                    for (LivingEntity e : Fx.nearby(p.getLocation(), 12, p)) {
                        if (!enemy(e)) continue;
                        Fx.quietEffect(e, PotionEffectType.SLOWNESS, 20, 4);
                        Fx.quietEffect(e, PotionEffectType.MINING_FATIGUE, 20, 2);
                    }
                    for (Entity e : p.getNearbyEntities(12, 12, 12)) if (e instanceof Projectile pr && !p.equals(pr.getShooter())) e.setVelocity(e.getVelocity().multiply(0.6));
                    if (t % 10 == 0) Fx.ring(p.getLocation(), 12, Particle.ENCHANT, 40);
                }));

        r.add(Power.form("repulsion_field", "Repulsion Field", Material.SHIELD,
                "A force field: arrows bounce off and creatures are shoved away from you.")
                .tick(1, (p, t) -> {
                    for (Entity e : p.getNearbyEntities(4, 4, 4)) {
                        if (e instanceof Projectile pr && !p.equals(pr.getShooter())) {
                            Vector away = e.getLocation().toVector().subtract(p.getLocation().toVector());
                            if (away.lengthSquared() > 0.01) e.setVelocity(away.normalize().multiply(1.5));
                        } else if (t % 5 == 0 && e instanceof LivingEntity le && enemy(le) && e.getLocation().distanceSquared(p.getLocation()) < 6) {
                            Fx.knock(e, p.getLocation(), 0.9, 0.3);
                        }
                    }
                    if (t % 10 == 0) Fx.rainbowRing(p.getLocation().add(0, 1, 0), 2.2, 24, 0.8f);
                }));

        r.add(Power.form("event_horizon", "Event Horizon", Material.CRYING_OBSIDIAN,
                "Become a walking black hole: everything near you is dragged in and crushed.")
                .tick(2, (p, t) -> {
                    Location c = p.getLocation().add(0, 1, 0);
                    c.getWorld().spawnParticle(Particle.REVERSE_PORTAL, c, 10, 3, 2, 3, 0.1);
                    for (LivingEntity e : Fx.nearby(c, 12, p)) {
                        if (!enemy(e)) continue;
                        Fx.pull(e, c, 0.35);
                        if (t % 20 == 0 && e.getLocation().distance(c) < 3.5) Fx.damage(e, 4, p);
                    }
                }));

        r.add(Power.form("retribution_form", "Retribution", Material.CACTUS,
                "Anyone who strikes you is struck back harder and thrown away."));

        r.add(Power.form("kinetic_form", "Kinetic Form", Material.PISTON,
                "Your punches carry the force of a cannon: targets are launched and explode on impact."));

        r.add(Power.form("all_seeing_eye", "All-Seeing Eye", Material.ENDER_EYE,
                "See in the dark and see every living thing within 80 blocks through walls.")
                .tick(20, (p, t) -> {
                    Fx.quietEffect(p, PotionEffectType.NIGHT_VISION, 400, 0);
                    for (LivingEntity e : Fx.nearby(p.getLocation(), 80, p)) Fx.quietEffect(e, PotionEffectType.GLOWING, 30, 0);
                })
                .disable(p -> p.removePotionEffect(PotionEffectType.NIGHT_VISION)));

        r.add(Power.form("tidal_form", "Tidal Form", Material.HEART_OF_THE_SEA,
                "Become one with the sea: breathe and race underwater, and waves crash into anyone near you.")
                .tick(10, (p, t) -> {
                    Fx.quietEffect(p, PotionEffectType.WATER_BREATHING, 400, 0);
                    Fx.quietEffect(p, PotionEffectType.DOLPHINS_GRACE, 400, 2);
                    Fx.quietEffect(p, PotionEffectType.CONDUIT_POWER, 400, 0);
                    p.getWorld().spawnParticle(Particle.SPLASH, p.getLocation().add(0, 1, 0), 10, 0.5, 0.8, 0.5, 0.1);
                    if (t % 40 == 0) for (LivingEntity e : Fx.nearby(p.getLocation(), 6, p)) {
                        if (!enemy(e)) continue;
                        Fx.knock(e, p.getLocation(), 1.1, 0.4);
                        Fx.damage(e, 3, p);
                        e.getWorld().spawnParticle(Particle.SPLASH, e.getLocation().add(0, 1, 0), 30, 0.4, 0.6, 0.4, 0.2);
                    }
                })
                .disable(p -> {
                    p.removePotionEffect(PotionEffectType.WATER_BREATHING);
                    p.removePotionEffect(PotionEffectType.DOLPHINS_GRACE);
                    p.removePotionEffect(PotionEffectType.CONDUIT_POWER);
                }));

        r.add(Power.form("sanctuary", "Sanctuary", Material.POPPY,
                "A holy aura: players near you are healed while monsters near you burn.")
                .tick(20, (p, t) -> {
                    Fx.ring(p.getLocation(), 8, Particle.END_ROD, 32);
                    for (LivingEntity e : Fx.nearby(p.getLocation(), 8, p)) {
                        if (e instanceof Mob m && m instanceof org.bukkit.entity.Monster) { m.setFireTicks(60); Fx.damage(m, 2, p); continue; }
                        if (!(e instanceof Player)) continue;
                        AttributeInstance max = e.getAttribute(Attribute.MAX_HEALTH);
                        if (max != null) e.setHealth(Math.min(max.getValue(), e.getHealth() + 2));
                        e.getWorld().spawnParticle(Particle.HEART, e.getLocation().add(0, 2, 0), 1);
                    }
                }));
    }
}
