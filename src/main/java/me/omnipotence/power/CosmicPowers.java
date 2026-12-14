package me.omnipotence.power;

import me.omnipotence.Fx;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;

import static me.omnipotence.power.Spells.COSMIC;
import static me.omnipotence.power.Spells.VOID;

/** Powers of the stars, space and gravity. */
final class CosmicPowers {

    private CosmicPowers() {}

    static void register(PowerRegistry r) {
        var C = Power.Category.COSMIC;

        r.add(Power.active("star_bolt", "Star Bolt", Material.NETHER_STAR, C, 2,
                "Fire a blazing star that bursts on impact.", p -> Spells.bolt(p, COSMIC, 1.8, 70, 0.6, 10, 2f)));

        r.add(Power.active("comet_volley", "Comet Volley", Material.FIREWORK_STAR, C, 8,
                "Six homing comets streak toward your enemies.", p -> Spells.volley(p, COSMIC, 6, 0.25, 1.3, 9, 0.18)));

        r.add(Power.active("big_bang", "Big Bang", Material.END_CRYSTAL, C, 45,
                "Detonate the birth of a universe around you.", p -> {
                    Location c = p.getLocation();
                    Spells.circle(c, COSMIC, 6, 30);
                    Fx.later(30, () -> {
                        Fx.explode(c.clone().add(0, 1, 0), 8f, false, p);
                        Spells.nova(p, c, COSMIC, 24, 18, 2.5);
                    });
                    return true;
                }));

        r.add(Power.active("gravity_well", "Gravity Well", Material.HEAVY_CORE, C, 18,
                "Bend space into a pit that drags enemies in and crushes them for 8 seconds.",
                p -> Spells.zone(p, Fx.targetLoc(p, 80), COSMIC, 10, 8, 3, 0.45)));

        r.add(Power.active("asteroid_belt", "Asteroid Belt", Material.COBBLED_DEEPSLATE, C, 25,
                "Forty asteroids rain down on a huge area.", p -> Spells.rain(p, Fx.targetLoc(p, 100), COSMIC, 16, 40, 7)));

        r.add(Power.active("constellation", "Constellation Strike", Material.GLOWSTONE_DUST, C, 15,
                "Link up to 8 enemies in a constellation of light, then strike them all at once.", p -> {
                    List<LivingEntity> stars = new ArrayList<>(Spells.enemiesNear(p, p.getLocation(), 30));
                    if (stars.isEmpty()) return false;
                    if (stars.size() > 8) stars = stars.subList(0, 8);
                    List<LivingEntity> fin = stars;
                    Fx.repeat(30, 1, i -> {
                        for (int k = 0; k < fin.size(); k++) {
                            LivingEntity a = fin.get(k), b = fin.get((k + 1) % fin.size());
                            Location la = a.getEyeLocation().add(0, 0.6, 0), lb = b.getEyeLocation().add(0, 0.6, 0);
                            Vector st = lb.toVector().subtract(la.toVector()).multiply(1 / 12.0);
                            for (int s = 0; s < 12; s++) Fx.dust(la.add(st), Color.fromRGB(200, 220, 255), 0.9f, 1, 0);
                            Fx.dust(a.getEyeLocation().add(0, 0.6, 0), Color.WHITE, 2.5f, 3, 0.1);
                        }
                        if (i == 29) for (LivingEntity e : fin) { Fx.lightning(e.getLocation(), p); Fx.damage(e, 12, p); }
                    });
                    return true;
                }));

        r.add(Power.active("orbital_cannon", "Orbital Cannon", Material.BEACON, C, 30,
                "A satellite laser locks onto your target for 4 seconds, then fires a final blast.", p -> {
                    Location t = Fx.ground(Fx.targetLoc(p, 150));
                    Spells.pillar(p, t, COSMIC, 4, 5, 6);
                    Fx.later(80, () -> Fx.explode(t, 10f, false, p));
                    return true;
                }));

        r.add(Power.active("shooting_stars", "Shooting Stars", Material.SPECTRAL_ARROW, C, 12,
                "Eight stars circle you, then each hunts down an enemy.", p -> Spells.orbitals(p, COSMIC, 8, 8)));

        r.add(Power.active("nebula", "Nebula", Material.PURPLE_DYE, C, 20,
                "A glittering nebula blinds and burns everything inside it for 10 seconds.", p -> {
                    Location c = Fx.targetLoc(p, 80);
                    Fx.repeat(20, 10, i -> { for (LivingEntity e : Spells.enemiesNear(p, c, 12)) Fx.quietEffect(e, PotionEffectType.BLINDNESS, 30, 0); });
                    return Spells.zone(p, c, COSMIC, 12, 10, 1.5, 0);
                }));

        r.add(Power.active("wormhole_drop", "Wormhole Drop", Material.ENDER_EYE, C, 20,
                "Open a wormhole under your enemies that drops them from 60 blocks up.", p -> {
                    Location t = Fx.targetLoc(p, 80);
                    List<LivingEntity> list = Spells.enemiesNear(p, t, 10);
                    if (list.isEmpty()) return false;
                    for (LivingEntity e : list) {
                        e.getWorld().spawnParticle(Particle.REVERSE_PORTAL, e.getLocation(), 60, 0.5, 1, 0.5, 0.1);
                        e.teleport(e.getLocation().add(0, 60, 0));
                    }
                    Fx.sound(t, Sound.BLOCK_END_PORTAL_SPAWN, 2f, 1.5f);
                    return true;
                }));

        r.add(Power.active("moonfall", "Moonfall", Material.END_STONE, C, 60,
                "Pull a small moon out of the sky and crash it into your target.", p -> {
                    Location t = Fx.ground(Fx.targetLoc(p, 150));
                    Fx.sound(t, Sound.ENTITY_ENDER_DRAGON_GROWL, 4f, 0.4f);
                    Fx.repeat(60, 1, i -> {
                        Location m = t.clone().add(0, 60 - i, 0);
                        for (int k = 0; k < 60; k++) {
                            Vector v = new Vector(Fx.rng().nextGaussian(), Fx.rng().nextGaussian(), Fx.rng().nextGaussian()).normalize().multiply(6);
                            Fx.dust(m.clone().add(v), Spells.mix(Color.fromRGB(230, 230, 210), Color.fromRGB(150, 150, 140), Fx.rng().nextDouble()), 3f, 1, 0);
                        }
                        if (i == 59) {
                            Fx.explode(t, 14f, true, p);
                            Spells.nova(p, t, COSMIC, 28, 20, 3);
                        }
                    });
                    return true;
                }));

        r.add(Power.active("solar_wind", "Solar Wind", Material.SUNFLOWER, C, 12,
                "A burning wall of solar wind sweeps everything away.", p -> Spells.wave(p, Spells.FIRE, 35, 8, 8, 2)));

        r.add(Power.active("zero_point", "Zero-Point Lance", Material.END_ROD, C, 15,
                "A piercing lance of pure vacuum energy, 100 blocks long.", p -> Spells.ray(p, COSMIC, 100, 2, 22)));

        r.add(Power.active("galaxy_spiral", "Galaxy Spiral", Material.AMETHYST_CLUSTER, C, 30,
                "A whole spinning galaxy forms around you, its arms shredding enemies.", p -> {
                    Fx.sound(p.getLocation(), Sound.BLOCK_BEACON_AMBIENT, 3f, 0.5f);
                    Fx.repeat(100, 1, i -> {
                        Location c = p.getLocation().add(0, 0.5, 0);
                        for (int arm = 0; arm < 3; arm++) {
                            for (double rr = 1; rr < 20; rr += 0.8) {
                                double a = arm * Math.PI * 2 / 3 + rr * 0.35 + i * 0.12;
                                Location l = c.clone().add(Math.cos(a) * rr, 0, Math.sin(a) * rr);
                                Fx.dust(l, Fx.rainbow(rr / 20 + arm / 3.0), 1.6f, 1, 0.1);
                            }
                        }
                        if (i % 10 == 0) for (LivingEntity e : Spells.enemiesNear(p, c, 20)) {
                            Fx.damage(e, 4, p);
                            Vector in = c.toVector().subtract(e.getLocation().toVector()).setY(0);
                            Vector spin = new Vector(-in.getZ(), 0, in.getX());
                            if (spin.lengthSquared() > 0.01) e.setVelocity(spin.normalize().multiply(0.8).add(in.normalize().multiply(0.2)));
                        }
                    });
                    return true;
                }));

        r.add(Power.active("pulsar", "Pulsar", Material.SEA_LANTERN, C, 25,
                "Become a pulsar: ten blasts of energy pulse out of you.", p -> {
                    Fx.repeat(10, 10, i -> Spells.nova(p, p.getLocation(), COSMIC, 9, 5, 1.2));
                    return true;
                }));

        r.add(Power.active("singularity_lance", "Singularity Lance", Material.ECHO_SHARD, C, 15,
                "A spear of collapsed space that drags enemies with it, then implodes.", p -> {
                    Spells.ray(p, VOID, 60, 1.5, 6);
                    Location end = Fx.targetLoc(p, 60);
                    for (LivingEntity e : Spells.enemiesNear(p, end, 14)) Fx.pull(e, end, 1.6);
                    Fx.later(15, () -> { Fx.explode(end, 6f, false, p); Spells.burst(end, VOID, 5); });
                    return true;
                }));

        r.add(Power.active("star_armor", "Star Armor", Material.DIAMOND_CHESTPLATE, C, 40,
                "Wrap yourself in starlight: huge protection and strength for 20 seconds.", p -> {
                    Fx.effect(p, PotionEffectType.RESISTANCE, 400, 2);
                    Fx.effect(p, PotionEffectType.ABSORPTION, 400, 4);
                    Fx.effect(p, PotionEffectType.STRENGTH, 400, 1);
                    Fx.repeat(100, 4, i -> {
                        for (int k = 0; k < 6; k++) {
                            double a = i * 0.3 + k * Math.PI / 3;
                            Fx.dust(p.getLocation().add(Math.cos(a) * 0.9, 0.3 + (k % 3) * 0.6, Math.sin(a) * 0.9), Fx.rainbow(k / 6.0), 1.2f, 1, 0);
                        }
                    });
                    return true;
                }));

        r.add(Power.active("cosmic_ray_rain", "Cosmic Rays", Material.LIGHT, C, 20,
                "Beams from deep space strike every enemy within 40 blocks.", p -> {
                    List<LivingEntity> list = Spells.enemiesNear(p, p.getLocation(), 40);
                    if (list.isEmpty()) return false;
                    for (LivingEntity e : list) Spells.pillar(p, e.getLocation(), COSMIC, 1, 2, 7);
                    return true;
                }));

        r.add(Power.active("meteor_swarm", "Meteor Swarm", Material.FIRE_CHARGE, C, 35,
                "A swarm of real meteors crashes down all around your target.", p -> {
                    Location t = Fx.targetLoc(p, 120);
                    Fx.repeat(20, 3, i -> DestructionPowers.dropMeteor(p, Fx.randomAround(t, 20).add(0, 55, 0), 4f));
                    return true;
                }));
    }
}
