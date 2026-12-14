package me.omnipotence.power;

import me.omnipotence.Fx;
import me.omnipotence.OmnipotencePlugin;
import me.omnipotence.Text;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Skeleton;
import org.bukkit.entity.Vex;
import org.bukkit.entity.Zombie;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static me.omnipotence.power.Spells.BLOOD;
import static me.omnipotence.power.Spells.SOUL;
import static me.omnipotence.power.Spells.VENOM;

/** Death, blood and souls. */
final class NecroPowers {

    private NecroPowers() {}

    private static void heal(Player p, double amount) {
        if (OmnipotencePlugin.get().powers().isWounded(p)) return;
        AttributeInstance max = p.getAttribute(Attribute.MAX_HEALTH);
        p.setHealth(Math.min(max == null ? 20 : max.getValue(), p.getHealth() + amount));
    }

    static void register(PowerRegistry r) {
        var C = Power.Category.NECROMANCY;

        r.add(Power.active("raise_dead", "Raise the Dead", Material.ROTTEN_FLESH, C, 30,
                "Corpses claw their way out of the ground to fight for you.", p -> {
                    Location t = Fx.targetLoc(p, 40);
                    Spells.circle(Fx.ground(t), SOUL, 5, 30);
                    for (int i = 0; i < 8; i++) {
                        Location l = Fx.ground(Fx.randomAround(t, 5));
                        int k = i;
                        Fx.later(10 + i * 3L, () -> {
                            l.getWorld().spawnParticle(Particle.BLOCK, l, 30, 0.4, 0.1, 0.4, 0, l.clone().subtract(0, 1, 0).getBlock().getBlockData());
                            if (k % 2 == 0) SummonPowers.minion(Skeleton.class, l, p, 60, s -> s.getEquipment().setItemInMainHand(new ItemStack(Material.BOW)));
                            else SummonPowers.minion(Zombie.class, l, p, 60, z -> { z.setShouldBurnInDay(false); z.setAdult(); });
                        });
                    }
                    Fx.sound(t, Sound.ENTITY_ZOMBIE_VILLAGER_CONVERTED, 2f, 0.4f);
                    return true;
                }));

        r.add(Power.active("bone_spear", "Bone Spear", Material.BONE, C, 3,
                "Hurl a spear of sharpened bone.", p -> Spells.bolt(p, SOUL, 2.2, 70, 0.4, 14, 0)));

        r.add(Power.active("blood_lance", "Blood Lance", Material.REDSTONE, C, 8,
                "A lance of blood that pierces everything and heals you for each hit.", p -> Spells.ray(p, BLOOD, 50, 1.3, 16)));

        r.add(Power.active("blood_nova", "Blood Nova", Material.REDSTONE_BLOCK, C, 15,
                "Your blood erupts outward in a crimson wave.", p -> Spells.nova(p, p.getLocation(), BLOOD, 14, 10, 1.4)));

        r.add(Power.active("siphon", "Siphon", Material.RED_DYE, C, 20,
                "For 6 seconds you drain the life of everything around you.", p -> Spells.zone(p, p.getLocation(), BLOOD, 10, 6, 3, 0.05)));

        r.add(Power.active("soul_storm", "Soul Storm", Material.SOUL_LANTERN, C, 12,
                "Twelve screaming souls hunt down your enemies.", p -> Spells.volley(p, SOUL, 12, 0.4, 1.2, 6, 0.3)));

        r.add(Power.active("death_mark", "Mark of Death", Material.WITHER_ROSE, C, 25,
                "Mark a creature. In 5 seconds, death comes for it.", p -> Spells.curse(p, SOUL, 60, 2, (e, pl) -> {
                    if (e instanceof Player v) Text.title(v, "<dark_red><bold>MARKED", "<gray>death comes in 5 seconds", 0, 60, 10);
                    Fx.repeat(100, 2, i -> {
                        if (!e.isValid()) return;
                        Fx.dust(e.getEyeLocation().add(0, 1, 0), Color.BLACK, 2f, 3, 0.2);
                        e.getWorld().spawnParticle(Particle.SOUL, e.getEyeLocation().add(0, 1, 0), 1, 0.2, 0.2, 0.2, 0);
                        if (i == 49) {
                            Fx.damage(e, 30, pl);
                            Spells.burst(e.getEyeLocation(), SOUL, 3);
                            Fx.sound(e.getLocation(), Sound.ENTITY_WITHER_DEATH, 1f, 1.4f);
                        }
                    });
                })));

        r.add(Power.active("bone_explosion", "Bone Explosion", Material.BONE_BLOCK, C, 12,
                "Explode a storm of bone shrapnel at your target.", p -> {
                    Location t = Fx.targetLoc(p, 80);
                    Fx.explode(t, 4f, false, p);
                    for (int k = 0; k < 40; k++) {
                        Vector v = new Vector(Fx.rng().nextGaussian(), Math.abs(Fx.rng().nextGaussian()), Fx.rng().nextGaussian()).normalize().multiply(0.8);
                        t.getWorld().spawnParticle(Particle.ITEM, t, 0, v.getX(), v.getY(), v.getZ(), 1, new ItemStack(Material.BONE));
                    }
                    return Spells.nova(p, t, SOUL, 9, 10, 1);
                }));

        r.add(Power.active("grave_hands", "Grave Hands", Material.MUD, C, 15,
                "Rotting hands burst from the ground and pin your enemies in place.", p -> {
                    Location t = Fx.targetLoc(p, 60);
                    List<LivingEntity> list = Spells.enemiesNear(p, t, 10);
                    if (list.isEmpty()) return false;
                    for (LivingEntity e : list) {
                        Fx.effect(e, PotionEffectType.SLOWNESS, 80, 10);
                        ControlPowers.tempAttr(e, Attribute.JUMP_STRENGTH, "omni_grave", -5, 4);
                        Fx.damage(e, 6, p);
                        Fx.repeat(20, 4, i -> {
                            if (!e.isValid()) return;
                            for (int h = 0; h < 4; h++) {
                                double a = h * Math.PI / 2 + i * 0.2;
                                Fx.dust(e.getLocation().add(Math.cos(a) * 0.5, 0.2 + (i % 5) * 0.15, Math.sin(a) * 0.5), Color.fromRGB(90, 110, 70), 1.4f, 1, 0);
                            }
                        });
                    }
                    Fx.sound(t, Sound.BLOCK_ROOTED_DIRT_BREAK, 2f, 0.4f);
                    return true;
                }));

        r.add(Power.active("plague", "Plague", Material.FERMENTED_SPIDER_EYE, C, 20,
                "Infect a creature with a plague that jumps to everyone near it.", p -> {
                    LivingEntity first = Fx.targetEntity(p, 60);
                    if (first == null) return false;
                    Set<LivingEntity> sick = new HashSet<>();
                    sick.add(first);
                    Fx.repeat(10, 20, i -> {
                        Set<LivingEntity> next = new HashSet<>();
                        for (LivingEntity e : sick) {
                            if (!e.isValid()) continue;
                            Spells.hit(e, p, VENOM, 3);
                            Spells.burst(e.getEyeLocation(), VENOM, 1);
                            for (LivingEntity n : Spells.enemiesNear(p, e.getLocation(), 5)) next.add(n);
                        }
                        sick.addAll(next);
                    });
                    return true;
                }));

        r.add(Power.active("blood_moon", "Blood Moon", Material.RED_CANDLE, C, 60,
                "Turn the sky red. For 20 seconds every enemy within 30 blocks rots.", p -> {
                    p.getWorld().setTime(18000);
                    Text.broadcast("<dark_red><bold>☾ A BLOOD MOON RISES ☾");
                    Fx.repeat(20, 20, i -> {
                        Location c = p.getLocation();
                        Fx.dust(c.clone().add(0, 12, 0), Color.fromRGB(160, 0, 0), 3f, 80, 18);
                        for (LivingEntity e : Spells.enemiesNear(p, c, 30)) { Fx.quietEffect(e, PotionEffectType.WITHER, 40, 1); Fx.damage(e, 1, p); }
                    });
                    return true;
                }));

        r.add(Power.active("soul_chains", "Soul Chains", Material.IRON_BARS, C, 20,
                "Chain every enemy near you to the spot they stand on for 6 seconds.", p -> {
                    Map<LivingEntity, Location> anchors = new HashMap<>();
                    for (LivingEntity e : Spells.enemiesNear(p, p.getLocation(), 15)) anchors.put(e, e.getLocation());
                    if (anchors.isEmpty()) return false;
                    Fx.repeat(60, 2, i -> {
                        for (Map.Entry<LivingEntity, Location> a : anchors.entrySet()) {
                            LivingEntity e = a.getKey();
                            if (!e.isValid()) continue;
                            if (e.getLocation().distance(a.getValue()) > 1.5) Fx.pull(e, a.getValue(), 0.8);
                            Vector st = e.getLocation().add(0, 1, 0).toVector().subtract(a.getValue().toVector()).multiply(1 / 6.0);
                            Location l = a.getValue().clone();
                            for (int s = 0; s < 6; s++) Fx.dust(l.add(st), Color.fromRGB(110, 240, 255), 0.8f, 1, 0);
                        }
                    });
                    return true;
                }));

        r.add(Power.active("reaper_swing", "Reaper's Swing", Material.NETHERITE_HOE, C, 8,
                "Swing a giant spectral scythe in front of you.", p -> {
                    Location c = p.getLocation();
                    Vector f = p.getLocation().getDirection().setY(0).normalize();
                    Fx.sound(c, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 2f, 0.5f);
                    for (int k = -9; k <= 9; k++) {
                        double a = Math.toRadians(k * 10);
                        Vector d = f.clone().rotateAroundY(a);
                        for (double rr = 2; rr <= 8; rr += 0.7) Fx.dust(c.clone().add(d.clone().multiply(rr)).add(0, 1.2, 0), Spells.mix(Color.fromRGB(110, 240, 255), Color.BLACK, rr / 8), 1.6f, 1, 0);
                    }
                    for (LivingEntity e : Spells.enemiesNear(p, c, 8.5)) {
                        Vector to = e.getLocation().toVector().subtract(c.toVector()).setY(0);
                        if (to.lengthSquared() > 0.01 && to.normalize().angle(f) < Math.PI / 2) { Fx.damage(e, 20, p); SOUL.onHit().accept(e, p); }
                    }
                    return true;
                }));

        r.add(Power.active("skeleton_legion", "Skeleton Legion", Material.SKELETON_SKULL, C, 30,
                "Six skeleton archers rise to shoot your enemies.", p -> {
                    for (int i = 0; i < 6; i++)
                        SummonPowers.minion(Skeleton.class, Fx.ground(Fx.randomAround(p.getLocation(), 4)), p, 60, s -> {
                            s.getEquipment().setItemInMainHand(new ItemStack(Material.BOW));
                            s.getEquipment().setHelmet(new ItemStack(Material.IRON_HELMET));
                            s.setShouldBurnInDay(false);
                        });
                    Fx.sound(p.getLocation(), Sound.ENTITY_SKELETON_AMBIENT, 2f, 0.6f);
                    return true;
                }));

        r.add(Power.active("exsanguinate", "Exsanguinate", Material.SPIDER_EYE, C, 20,
                "Rip out 40% of a creature's life and take it for yourself.", p -> Spells.curse(p, BLOOD, 50, 0, (e, pl) -> {
                    double take = Math.max(2, e.getHealth() * 0.4);
                    Fx.damage(e, take, pl);
                    heal(pl, take);
                })));

        r.add(Power.active("banshee_wail", "Banshee Wail", Material.GHAST_TEAR, C, 15,
                "A deafening wail of the dead stuns everything around you.", p -> {
                    for (LivingEntity e : Spells.enemiesNear(p, p.getLocation(), 16)) { Fx.effect(e, PotionEffectType.NAUSEA, 160, 0); Fx.effect(e, PotionEffectType.SLOWNESS, 100, 2); }
                    Fx.sound(p.getLocation(), Sound.ENTITY_GHAST_HURT, 3f, 0.5f);
                    return Spells.nova(p, p.getLocation(), SOUL, 16, 6, 1);
                }));

        r.add(Power.active("undying_pact", "Undying Pact", Material.TOTEM_OF_UNDYING, C, 60,
                "Make a deal with death: 10 seconds of near-immunity, then a burst of healing.", p -> {
                    Fx.effect(p, PotionEffectType.RESISTANCE, 200, 4);
                    Fx.repeat(20, 10, i -> p.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, p.getLocation().add(0, 1, 0), 10, 0.4, 0.8, 0.4, 0.1));
                    Fx.later(200, () -> heal(p, 20));
                    return true;
                }));

        r.add(Power.active("ghost_horde", "Ghost Horde", Material.PHANTOM_MEMBRANE, C, 30,
                "Twelve ghosts pour out of the ground and swarm your enemies.", p -> {
                    for (int i = 0; i < 12; i++) SummonPowers.minion(Vex.class, p.getLocation().add(Fx.rng().nextDouble(-3, 3), 1, Fx.rng().nextDouble(-3, 3)), p, 25, null);
                    return true;
                }));
    }
}
