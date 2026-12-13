package me.omnipotence.power;

import me.omnipotence.Fx;
import me.omnipotence.Keys;
import me.omnipotence.OmnipotencePlugin;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Chicken;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EvokerFangs;
import org.bukkit.entity.Firework;
import org.bukkit.entity.IronGolem;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Phantom;
import org.bukkit.entity.Player;
import org.bukkit.entity.Vex;
import org.bukkit.entity.WitherSkeleton;
import org.bukkit.entity.Wolf;
import org.bukkit.entity.Zombie;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.util.Vector;

import java.util.function.Consumer;

import static me.omnipotence.power.Power.Category.SUMMONS;

public final class SummonPowers {

    private SummonPowers() {}

    /** Spawns a creature that serves the caster, attacks nearby enemies and vanishes after a while. */
    public static <T extends Mob> T minion(Class<T> type, Location at, Player owner, int lifeSeconds, Consumer<T> setup) {
        T m = at.getWorld().spawn(at, type, e -> {
            Keys.tag(e, OmnipotencePlugin.get().keys().minion, owner.getUniqueId().toString());
            e.setPersistent(false);
            e.setRemoveWhenFarAway(true);
            if (setup != null) setup.accept(e);
        });
        LivingEntity target = nearestEnemy(m, owner, 30);
        if (target != null) m.setTarget(target);
        at.getWorld().spawnParticle(Particle.LARGE_SMOKE, at.clone().add(0, 1, 0), 15, 0.3, 0.5, 0.3, 0.02);
        Fx.later(lifeSeconds * 20L, () -> {
            if (m.isValid()) {
                m.getWorld().spawnParticle(Particle.SOUL, m.getLocation().add(0, 1, 0), 10, 0.3, 0.5, 0.3, 0.02);
                m.remove();
            }
        });
        return m;
    }

    public static LivingEntity nearestEnemy(Entity from, Player owner, double range) {
        LivingEntity best = null;
        double bd = range;
        String ownerId = owner.getUniqueId().toString();
        for (LivingEntity e : Fx.nearby(from.getLocation(), range, from)) {
            if (e.equals(owner)) continue;
            if (ownerId.equals(Keys.tagOf(e, OmnipotencePlugin.get().keys().minion))) continue;
            if (e instanceof Wolf w && owner.equals(w.getOwner())) continue;
            if (e instanceof IronGolem) continue;
            double d = e.getLocation().distance(from.getLocation());
            if (d < bd) { bd = d; best = e; }
        }
        return best;
    }

    static void register(PowerRegistry r) {

        r.add(Power.active("wolf_pack", "Wolf Pack", Material.BONE, SUMMONS, 20,
                "Summon a loyal pack of 6 wolves.", p -> {
                    for (int i = 0; i < 6; i++) {
                        Location l = Fx.ground(Fx.randomAround(p.getLocation(), 3));
                        minion(Wolf.class, l, p, 120, w -> { w.setOwner(p); w.setTamed(true); });
                    }
                    Fx.sound(p.getLocation(), Sound.ENTITY_EVOKER_PREPARE_SUMMON, 2f, 0.6f);
                    return true;
                }));

        r.add(Power.active("golem_guard", "Golem Guard", Material.CARVED_PUMPKIN, SUMMONS, 30,
                "Summon 3 iron golems that protect you.", p -> {
                    for (int i = 0; i < 3; i++) {
                        Location l = Fx.ground(Fx.randomAround(p.getLocation(), 4));
                        minion(IronGolem.class, l, p, 120, g -> g.setPlayerCreated(true));
                    }
                    Fx.sound(p.getLocation(), Sound.ENTITY_IRON_GOLEM_REPAIR, 2f, 0.6f);
                    return true;
                }));

        r.add(Power.active("vex_swarm", "Vex Swarm", Material.IRON_SWORD, SUMMONS, 20,
                "Unleash a swarm of 10 vexes on your enemies.", p -> {
                    for (int i = 0; i < 10; i++) {
                        Location l = p.getLocation().add(Fx.rng().nextDouble(-2, 2), 2 + Fx.rng().nextDouble(), Fx.rng().nextDouble(-2, 2));
                        minion(Vex.class, l, p, 30, v -> v.getEquipment().setItemInMainHand(new ItemStack(Material.IRON_SWORD)));
                    }
                    Fx.sound(p.getLocation(), Sound.ENTITY_EVOKER_PREPARE_SUMMON, 2f, 1f);
                    return true;
                }));

        r.add(Power.active("undead_legion", "Undead Legion", Material.ZOMBIE_HEAD, SUMMONS, 30,
                "Raise an army of undead that fights for you.", p -> {
                    Location t = Fx.targetLoc(p, 60);
                    for (int i = 0; i < 10; i++) {
                        Location l = Fx.ground(Fx.randomAround(t, 5));
                        l.getWorld().spawnParticle(Particle.SOUL, l, 10, 0.3, 0.1, 0.3, 0.02);
                        if (i % 3 == 0) {
                            minion(WitherSkeleton.class, l, p, 60, s -> s.getEquipment().setItemInMainHand(new ItemStack(Material.NETHERITE_SWORD)));
                        } else {
                            minion(Zombie.class, l, p, 60, z -> {
                                z.setAdult();
                                z.setShouldBurnInDay(false);
                                z.getEquipment().setHelmet(new ItemStack(Material.GOLDEN_HELMET));
                                z.getEquipment().setItemInMainHand(new ItemStack(Material.GOLDEN_SWORD));
                            });
                        }
                    }
                    Fx.sound(t, Sound.ENTITY_ZOMBIE_VILLAGER_CONVERTED, 2f, 0.5f);
                    return true;
                }));

        r.add(Power.active("phantom_swarm", "Phantom Swarm", Material.PHANTOM_MEMBRANE, SUMMONS, 25,
                "Phantoms dive at your enemies from the sky.", p -> {
                    for (int i = 0; i < 6; i++) {
                        Location l = p.getLocation().add(Fx.rng().nextDouble(-4, 4), 6, Fx.rng().nextDouble(-4, 4));
                        minion(Phantom.class, l, p, 45, ph -> { ph.setSize(3); ph.setShouldBurnInDay(false); });
                    }
                    Fx.sound(p.getLocation(), Sound.ENTITY_PHANTOM_AMBIENT, 2f, 0.7f);
                    return true;
                }));

        r.add(Power.active("kamikaze_creepers", "Charged Creeper Drop", Material.CREEPER_HEAD, SUMMONS, 20,
                "Drop 5 lit, charged creepers wherever you look.", p -> {
                    Location t = Fx.targetLoc(p, 100);
                    for (int i = 0; i < 5; i++) {
                        Location l = Fx.randomAround(t, 4).add(0, 6, 0);
                        Creeper c = minion(Creeper.class, l, p, 20, cr -> { cr.setPowered(true); cr.setMaxFuseTicks(40); });
                        c.ignite();
                    }
                    return true;
                }));

        r.add(Power.active("evoker_fangs", "Fang Line", Material.EMERALD, SUMMONS, 3,
                "A line of evoker fangs snaps up from the ground toward your target.", p -> {
                    Vector d = p.getLocation().getDirection().setY(0);
                    if (d.lengthSquared() < 0.01) return false;
                    d.normalize();
                    Location start = p.getLocation();
                    final Vector dir = d;
                    Fx.repeat(20, 1, i -> {
                        Location l = Fx.ground(start.clone().add(dir.clone().multiply(i * 1.2 + 1.5)));
                        l.getWorld().spawn(l, EvokerFangs.class, f -> f.setOwner(p));
                    });
                    Fx.sound(start, Sound.ENTITY_EVOKER_CAST_SPELL, 2f, 1f);
                    return true;
                }));

        r.add(Power.active("chicken_storm", "Chicken Storm", Material.EGG, SUMMONS, 10,
                "It's raining chickens. Don't ask.", p -> {
                    Location t = Fx.targetLoc(p, 80);
                    Fx.repeat(30, 2, i -> {
                        Location l = Fx.randomAround(t, 8).add(0, 15, 0);
                        Chicken c = l.getWorld().spawn(l, Chicken.class);
                        Fx.later(400, () -> { if (c.isValid()) c.remove(); });
                    });
                    Fx.sound(t, Sound.ENTITY_ITEM_PICKUP, 3f, 0.5f);
                    return true;
                }));

        r.add(Power.active("fireworks_show", "Fireworks Show", Material.FIREWORK_STAR, SUMMONS, 10,
                "Celebrate your greatness with a fireworks show.", p -> {
                    Location c = p.getLocation();
                    Fx.repeat(25, 4, i -> {
                        Location l = Fx.randomAround(c, 10).add(0, 1, 0);
                        l.getWorld().spawn(l, Firework.class, fw -> {
                            FireworkMeta m = fw.getFireworkMeta();
                            m.addEffect(FireworkEffect.builder()
                                    .withColor(Fx.rainbow(Fx.rng().nextDouble()), Fx.rainbow(Fx.rng().nextDouble()))
                                    .withFade(Color.WHITE)
                                    .with(FireworkEffect.Type.values()[Fx.rng().nextInt(FireworkEffect.Type.values().length)])
                                    .flicker(true).trail(true).build());
                            m.setPower(1 + Fx.rng().nextInt(2));
                            fw.setFireworkMeta(m);
                        });
                    });
                    return true;
                }));
    }
}
