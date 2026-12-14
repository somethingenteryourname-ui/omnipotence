package me.omnipotence.power;

import me.omnipotence.Fx;
import me.omnipotence.OmnipotencePlugin;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.entity.Bee;
import org.bukkit.entity.Endermite;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Frog;
import org.bukkit.entity.Goat;
import org.bukkit.entity.IronGolem;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.PolarBear;
import org.bukkit.entity.Silverfish;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;

import static me.omnipotence.power.Spells.EARTH;
import static me.omnipotence.power.Spells.NATURE;
import static me.omnipotence.power.Spells.VENOM;

/** Plants, animals and the wild. */
final class NaturePowers {

    private NaturePowers() {}

    static void register(PowerRegistry r) {
        var C = Power.Category.NATURE;

        r.add(Power.active("thorn_volley", "Thorn Volley", Material.SWEET_BERRIES, C, 6,
                "Fire a spray of poison thorns.", p -> Spells.volley(p, NATURE, 10, 0.3, 1.6, 5, 0)));

        r.add(Power.active("entangle", "Entangling Roots", Material.HANGING_ROOTS, C, 15,
                "Roots burst from the ground and hold everything in place for 6 seconds.", p -> Spells.zone(p, Fx.targetLoc(p, 60), NATURE, 8, 6, 1, 0)));

        r.add(Power.active("bee_swarm", "Bee Swarm", Material.BEEHIVE, C, 20,
                "Release an angry swarm of bees at your enemies.", p -> {
                    for (int i = 0; i < 12; i++) {
                        Bee b = SummonPowers.minion(Bee.class, p.getLocation().add(Fx.rng().nextDouble(-2, 2), 2, Fx.rng().nextDouble(-2, 2)), p, 30, null);
                        b.setAnger(600);
                    }
                    Fx.sound(p.getLocation(), Sound.ENTITY_BEE_LOOP_AGGRESSIVE, 2f, 1f);
                    return true;
                }));

        r.add(Power.active("bear_guardians", "Bear Guardians", Material.SNOWBALL, C, 30,
                "Three huge polar bears fight by your side.", p -> {
                    for (int i = 0; i < 3; i++) SummonPowers.minion(PolarBear.class, Fx.ground(Fx.randomAround(p.getLocation(), 3)), p, 60, null);
                    Fx.sound(p.getLocation(), Sound.ENTITY_POLAR_BEAR_WARNING, 2f, 0.8f);
                    return true;
                }));

        r.add(Power.active("goat_stampede", "Goat Stampede", Material.GOAT_HORN, C, 20,
                "A herd of goats charges forward, ramming everything in its way.", p -> {
                    Vector d = p.getLocation().getDirection().setY(0);
                    if (d.lengthSquared() < 0.01) return false;
                    d.normalize();
                    Vector side = new Vector(-d.getZ(), 0, d.getX());
                    List<Goat> goats = new ArrayList<>();
                    for (int i = -4; i <= 4; i++) {
                        Location l = Fx.ground(p.getLocation().add(side.clone().multiply(i * 1.5)).subtract(d.clone().multiply(2)));
                        goats.add(l.getWorld().spawn(l, Goat.class, g -> { g.setPersistent(false); g.setScreaming(true); }));
                    }
                    final Vector dir = d;
                    Fx.repeat(60, 1, i -> {
                        for (Goat g : goats) {
                            if (!g.isValid()) continue;
                            g.setVelocity(dir.clone().multiply(0.9).setY(g.getVelocity().getY()));
                            g.setRotation((float) Math.toDegrees(Math.atan2(-dir.getX(), dir.getZ())), 0);
                            for (LivingEntity e : Spells.enemiesNear(p, g.getLocation(), 1.6)) {
                                if (e instanceof Goat) continue;
                                Fx.damage(e, 6, p);
                                e.setVelocity(dir.clone().multiply(2).setY(0.8));
                            }
                            if (i == 59) { g.getWorld().spawnParticle(Particle.CLOUD, g.getLocation(), 10, 0.3, 0.3, 0.3, 0.05); g.remove(); }
                        }
                    });
                    Fx.sound(p.getLocation(), Sound.ENTITY_GOAT_SCREAMING_RAM_IMPACT, 2f, 1f);
                    return true;
                }));

        r.add(Power.active("vine_whip", "Vine Whip", Material.VINE, C, 5,
                "Lash out with a vine that rips your target toward you.", p -> Spells.curse(p, NATURE, 25, 8, (e, pl) -> Fx.pull(e, pl.getLocation(), 2.2))));

        r.add(Power.active("treant", "Awaken Treant", Material.OAK_LOG, C, 45,
                "A giant tree spirit rises to protect you.", p -> {
                    Location l = Fx.ground(Fx.targetLoc(p, 20));
                    IronGolem g = SummonPowers.minion(IronGolem.class, l, p, 90, golem -> {
                        golem.setPlayerCreated(true);
                        golem.customName(me.omnipotence.Text.mm("<green><bold>Treant"));
                        AttributeInstance sc = golem.getAttribute(Attribute.SCALE);
                        if (sc != null) sc.setBaseValue(1.8);
                    });
                    Fx.repeat(450, 4, i -> { if (g.isValid()) g.getWorld().spawnParticle(Particle.COMPOSTER, g.getLocation().add(0, 3, 0), 6, 1, 1.5, 1, 0); });
                    return true;
                }));

        r.add(Power.active("spore_cloud", "Spore Cloud", Material.BROWN_MUSHROOM, C, 15,
                "Release a cloud of toxic spores for 8 seconds.", p -> Spells.zone(p, Fx.targetLoc(p, 60), VENOM, 9, 8, 2, 0)));

        r.add(Power.active("flower_bomb", "Flower Bomb", Material.POPPY, C, 10,
                "A blast of petals and thorns. Flowers bloom wherever it lands.", p -> {
                    Location t = Fx.ground(Fx.targetLoc(p, 60));
                    Material[] flowers = {Material.POPPY, Material.DANDELION, Material.CORNFLOWER, Material.ALLIUM, Material.OXEYE_DAISY, Material.AZURE_BLUET};
                    for (Block b : Fx.surface(t, 6)) {
                        Block up = b.getRelative(0, 1, 0);
                        if ((b.getType() == Material.GRASS_BLOCK || b.getType() == Material.DIRT) && up.getType().isAir() && Fx.rng().nextInt(3) == 0)
                            OmnipotencePlugin.get().tempBlocks().set(up, flowers[Fx.rng().nextInt(flowers.length)], 30);
                    }
                    t.getWorld().spawnParticle(Particle.CHERRY_LEAVES, t, 200, 5, 2, 5, 0);
                    return Spells.nova(p, t, NATURE, 10, 8, 1);
                }));

        r.add(Power.active("life_bloom", "Life Bloom", Material.SPORE_BLOSSOM, C, 30,
                "Heal yourself and every player near you, and keep healing for 10 seconds.", p -> {
                    for (LivingEntity e : Fx.nearby(p.getLocation(), 12, null)) {
                        if (!(e instanceof Player)) continue;
                        Fx.effect(e, PotionEffectType.REGENERATION, 200, 2);
                        AttributeInstance max = e.getAttribute(Attribute.MAX_HEALTH);
                        if (!(e instanceof Player pl && OmnipotencePlugin.get().powers().isWounded(pl)))
                            e.setHealth(Math.min(max == null ? 20 : max.getValue(), e.getHealth() + 8));
                        e.getWorld().spawnParticle(Particle.HEART, e.getLocation().add(0, 2, 0), 4, 0.4, 0.3, 0.4, 0);
                    }
                    p.getWorld().spawnParticle(Particle.SPORE_BLOSSOM_AIR, p.getLocation().add(0, 2, 0), 200, 6, 2, 6, 0);
                    return true;
                }));

        r.add(Power.active("stone_spikes", "Stone Spikes", Material.POINTED_DRIPSTONE, C, 8,
                "A wave of stone spikes tears through the ground, launching enemies.", p -> {
                    Vector d = p.getLocation().getDirection().setY(0);
                    if (d.lengthSquared() < 0.01) return false;
                    d.normalize();
                    Location start = p.getLocation();
                    final Vector dir = d;
                    Fx.repeat(14, 2, i -> {
                        Location c = Fx.ground(start.clone().add(dir.clone().multiply(3 + i * 2)));
                        for (int y = 0; y < 3; y++) {
                            Block b = c.clone().add(0, y, 0).getBlock();
                            if (b.getType().isAir()) OmnipotencePlugin.get().tempBlocks().set(b, y == 2 ? Material.POINTED_DRIPSTONE : Material.DRIPSTONE_BLOCK, 8);
                        }
                        for (LivingEntity e : Spells.enemiesNear(p, c, 2)) { Fx.damage(e, 10, p); EARTH.onHit().accept(e, p); }
                        Fx.sound(c, Sound.BLOCK_POINTED_DRIPSTONE_PLACE, 1.5f, 0.6f);
                    });
                    return true;
                }));

        r.add(Power.active("locust_plague", "Locust Plague", Material.SILVERFISH_SPAWN_EGG, C, 25,
                "A swarm of biting insects pours over your target.", p -> {
                    Location t = Fx.targetLoc(p, 40);
                    for (int i = 0; i < 16; i++) {
                        if (i % 2 == 0) SummonPowers.minion(Silverfish.class, Fx.ground(Fx.randomAround(t, 4)), p, 20, null);
                        else SummonPowers.minion(Endermite.class, Fx.ground(Fx.randomAround(t, 4)), p, 20, null);
                    }
                    return true;
                }));

        r.add(Power.active("toad_tongue", "Toad Tongue", Material.SLIME_BALL, C, 4,
                "Snap out a giant sticky tongue and yank a creature into your fists.", p -> Spells.curse(p, NATURE, 30, 4, (e, pl) -> {
                    e.setVelocity(pl.getLocation().toVector().subtract(e.getLocation().toVector()).normalize().multiply(2.5).setY(0.5));
                    Fx.sound(e.getLocation(), Sound.ENTITY_FROG_TONGUE, 2f, 0.6f);
                })));

        r.add(Power.active("frog_rain", "Rain of Frogs", Material.FROGSPAWN, C, 15,
                "Frogs fall from the sky. It's... unsettling.", p -> {
                    Location t = Fx.targetLoc(p, 60);
                    Fx.repeat(30, 2, i -> {
                        Location l = Fx.randomAround(t, 8).add(0, 15, 0);
                        Frog f = l.getWorld().spawn(l, Frog.class, fr -> fr.setPersistent(false));
                        Fx.later(300, () -> { if (f.isValid()) f.remove(); });
                        for (LivingEntity e : Spells.enemiesNear(p, Fx.ground(l), 1.5)) Fx.damage(e, 2, p);
                    });
                    return true;
                }));

        r.add(Power.active("predator_mark", "Predator's Mark", Material.SPYGLASS, C, 30,
                "Mark your prey: it glows for 30 seconds and you hunt faster and harder.", p -> Spells.curse(p, NATURE, 80, 0, (e, pl) -> {
                    Fx.effect(e, PotionEffectType.GLOWING, 600, 0);
                    Fx.effect(pl, PotionEffectType.SPEED, 600, 2);
                    Fx.effect(pl, PotionEffectType.STRENGTH, 600, 1);
                })));

        r.add(Power.active("beast_roar", "Beast Roar", Material.RAVAGER_SPAWN_EGG, C, 12,
                "A primal roar that blasts enemies away and weakens them.", p -> {
                    Fx.sound(p.getLocation(), Sound.ENTITY_RAVAGER_ROAR, 3f, 0.6f);
                    for (LivingEntity e : Spells.enemiesNear(p, p.getLocation(), 14)) Fx.effect(e, PotionEffectType.WEAKNESS, 160, 2);
                    return Spells.nova(p, p.getLocation(), Spells.WIND, 14, 4, 2.5);
                }));

        r.add(Power.active("overgrowth", "Overgrowth", Material.MOSS_BLOCK, C, 20,
                "The jungle swallows your target's surroundings for 20 seconds.", p -> {
                    Location t = Fx.ground(Fx.targetLoc(p, 60));
                    for (Block b : Fx.surface(t, 12)) {
                        if (!b.getType().isSolid() || !Fx.breakable(b)) continue;
                        OmnipotencePlugin.get().tempBlocks().set(b, Material.MOSS_BLOCK, 20);
                        Block up = b.getRelative(0, 1, 0);
                        if (up.getType().isAir() && Fx.rng().nextInt(4) == 0)
                            OmnipotencePlugin.get().tempBlocks().set(up, Fx.rng().nextBoolean() ? Material.AZALEA_LEAVES : Material.FLOWERING_AZALEA_LEAVES, 20);
                    }
                    for (LivingEntity e : Spells.enemiesNear(p, t, 12)) Fx.effect(e, PotionEffectType.SLOWNESS, 200, 2);
                    Fx.sound(t, Sound.BLOCK_MOSS_PLACE, 3f, 0.6f);
                    return true;
                }));

        r.add(Power.active("web_trap", "Web Trap", Material.COBWEB, C, 15,
                "Cobwebs burst around every enemy near your target.", p -> {
                    Location t = Fx.targetLoc(p, 60);
                    List<LivingEntity> list = Spells.enemiesNear(p, t, 10);
                    if (list.isEmpty()) return false;
                    for (LivingEntity e : list) {
                        for (int x = -1; x <= 1; x++) for (int y = 0; y <= 1; y++) for (int z = -1; z <= 1; z++) {
                            Block b = e.getLocation().getBlock().getRelative(x, y, z);
                            if (b.getType().isAir()) OmnipotencePlugin.get().tempBlocks().set(b, Material.COBWEB, 8);
                        }
                    }
                    return true;
                }));
    }

    @SuppressWarnings("unused")
    private static boolean isEntity(Entity e) { return e != null; }
}
