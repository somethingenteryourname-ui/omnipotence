package me.omnipotence.power;

import me.omnipotence.Fx;
import me.omnipotence.OmnipotencePlugin;
import me.omnipotence.Text;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static me.omnipotence.power.Spells.SHADOW;
import static me.omnipotence.power.Spells.VOID;

/** Darkness, stealth and fear. */
final class ShadowPowers {

    private ShadowPowers() {}

    private static ItemStack black(Material m) {
        ItemStack it = new ItemStack(m);
        if (it.getItemMeta() instanceof LeatherArmorMeta lm) { lm.setColor(Color.fromRGB(15, 10, 25)); it.setItemMeta(lm); }
        return it;
    }

    static void register(PowerRegistry r) {
        var C = Power.Category.SHADOW;

        r.add(Power.active("shadow_bolt", "Shadow Bolt", Material.INK_SAC, C, 2,
                "A bolt of living darkness that blinds what it hits.", p -> Spells.bolt(p, SHADOW, 1.7, 60, 0.5, 9, 0)));

        r.add(Power.active("shadow_step", "Shadow Step", Material.BLACK_DYE, C, 4,
                "Melt into the shadows and appear behind the nearest enemy.", p -> {
                    LivingEntity e = ArsenalPowers.nearestEnemy(p.getLocation(), p, 30, null);
                    if (e == null) return false;
                    Vector back = e.getLocation().getDirection().setY(0);
                    if (back.lengthSquared() < 0.01) back = new Vector(1, 0, 0);
                    Location to = e.getLocation().subtract(back.normalize().multiply(1.4));
                    to.setDirection(e.getLocation().toVector().subtract(to.toVector()));
                    Spells.burst(p.getLocation().add(0, 1, 0), SHADOW, 1.5);
                    p.teleport(to);
                    Spells.burst(to.clone().add(0, 1, 0), SHADOW, 1.5);
                    Fx.effect(e, PotionEffectType.DARKNESS, 60, 0);
                    Fx.sound(to, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 0.5f);
                    return true;
                }));

        r.add(Power.active("umbral_nova", "Umbral Nova", Material.BLACK_CONCRETE, C, 12,
                "Darkness explodes out of you in every direction.", p -> Spells.nova(p, p.getLocation(), SHADOW, 14, 10, 1.3)));

        r.add(Power.active("nightfall", "Nightfall", Material.BLACK_CANDLE, C, 25,
                "Smother everything within 40 blocks in total darkness for 8 seconds.", p -> {
                    List<LivingEntity> list = Spells.enemiesNear(p, p.getLocation(), 40);
                    for (LivingEntity e : list) { Fx.effect(e, PotionEffectType.BLINDNESS, 160, 0); Fx.effect(e, PotionEffectType.DARKNESS, 200, 0); }
                    p.getWorld().spawnParticle(Particle.SQUID_INK, p.getLocation(), 400, 15, 4, 15, 0.02);
                    Fx.sound(p.getLocation(), Sound.ENTITY_WARDEN_ROAR, 2f, 0.4f);
                    return !list.isEmpty();
                }));

        r.add(Power.active("shades", "Shades", Material.WITHER_SKELETON_SKULL, C, 30,
                "Four shadow warriors step out of the dark to fight for you.", p -> {
                    for (int i = 0; i < 4; i++) {
                        SummonPowers.minion(Zombie.class, Fx.ground(Fx.randomAround(p.getLocation(), 3)), p, 45, z -> {
                            z.setAdult();
                            z.setShouldBurnInDay(false);
                            z.getEquipment().setHelmet(new ItemStack(Material.WITHER_SKELETON_SKULL));
                            z.getEquipment().setChestplate(black(Material.LEATHER_CHESTPLATE));
                            z.getEquipment().setLeggings(black(Material.LEATHER_LEGGINGS));
                            z.getEquipment().setBoots(black(Material.LEATHER_BOOTS));
                            z.getEquipment().setItemInMainHand(new ItemStack(Material.NETHERITE_SWORD));
                            z.customName(Text.mm("<dark_gray>Shade"));
                        });
                    }
                    return true;
                }));

        r.add(Power.active("void_tendrils", "Void Tendrils", Material.TWISTING_VINES, C, 18,
                "Tendrils of the void grab every enemy around and drag them to one point.", p -> {
                    Location c = Fx.targetLoc(p, 40);
                    List<LivingEntity> list = Spells.enemiesNear(p, c, 16);
                    if (list.isEmpty()) return false;
                    Fx.repeat(30, 1, i -> {
                        for (LivingEntity e : list) {
                            if (!e.isValid()) continue;
                            Fx.pull(e, c, 0.9);
                            Vector st = e.getLocation().add(0, 1, 0).toVector().subtract(c.toVector()).multiply(1 / 10.0);
                            Location l = c.clone();
                            for (int s = 0; s < 10; s++) Spells.puff(l.add(st).add(0, Math.sin(i * 0.5 + s) * 0.15, 0), VOID, s / 10.0, 1.2f, 1, 0);
                            if (i % 10 == 0) Spells.hit(e, p, SHADOW, 3);
                        }
                    });
                    return true;
                }));

        r.add(Power.active("eclipse_beam", "Eclipse Beam", Material.OBSIDIAN, C, 10,
                "A beam of pure darkness, 70 blocks long.", p -> Spells.ray(p, SHADOW, 70, 1.5, 18)));

        r.add(Power.active("shadow_prison", "Shadow Prison", Material.BLACK_STAINED_GLASS, C, 15,
                "Seal a creature inside a cage of darkness for 6 seconds.", p -> Spells.curse(p, SHADOW, 50, 4, (e, pl) -> {
                    for (Block b : Fx.sphere(e.getLocation().add(0, 1, 0), 2, true))
                        if (b.getType().isAir()) OmnipotencePlugin.get().tempBlocks().set(b, Material.BLACK_STAINED_GLASS, 6);
                })));

        r.add(Power.active("dark_rain", "Dark Rain", Material.GRAY_DYE, C, 18,
                "Shards of darkness rain down over a wide area.", p -> Spells.rain(p, Fx.targetLoc(p, 80), SHADOW, 14, 30, 6)));

        r.add(Power.active("nightmare_realm", "Nightmare Realm", Material.SCULK, C, 30,
                "Pull everything near you into a realm of nightmares for 10 seconds.", p -> Spells.zone(p, p.getLocation(), SHADOW, 14, 10, 2, 0.12)));

        r.add(Power.active("abyssal_gaze", "Abyssal Gaze", Material.ENDER_EYE, C, 12,
                "Stare into a creature until the abyss stares back.", p -> Spells.curse(p, SHADOW, 60, 14, (e, pl) -> Fx.effect(e, PotionEffectType.WITHER, 100, 1))));

        r.add(Power.active("shadow_blades", "Shadow Blades", Material.NETHERITE_SWORD, C, 12,
                "Six blades of shadow orbit you, then strike.", p -> Spells.orbitals(p, SHADOW, 6, 9)));

        r.add(Power.active("blackout", "Blackout", Material.SCULK_SHRIEKER, C, 90,
                "Every other player in the world is plunged into darkness for 10 seconds.", p -> {
                    int n = 0;
                    for (Player o : p.getWorld().getPlayers()) {
                        if (o.equals(p)) continue;
                        Fx.effect(o, PotionEffectType.DARKNESS, 200, 0);
                        Fx.effect(o, PotionEffectType.BLINDNESS, 100, 0);
                        o.playSound(o.getLocation(), Sound.AMBIENT_CAVE, 2f, 0.5f);
                        n++;
                    }
                    Text.broadcast("<dark_gray><bold>The lights go out.");
                    return n > 0;
                }));

        r.add(Power.active("phantom_dash", "Phantom Dash", Material.PHANTOM_MEMBRANE, C, 6,
                "Dash 15 blocks as a shadow, slicing everything you pass, then vanish for 3 seconds.", p -> {
                    Set<LivingEntity> hit = new HashSet<>();
                    Vector d = Fx.dir(p).setY(0);
                    if (d.lengthSquared() < 0.01) return false;
                    d.normalize();
                    final Vector dir = d;
                    Fx.repeat(8, 1, i -> {
                        p.setVelocity(dir.clone().multiply(2.2).setY(0.05));
                        Spells.puff(p.getLocation().add(0, 1, 0), SHADOW, i / 8.0, 2f, 8, 0.4);
                        for (LivingEntity e : Spells.enemiesNear(p, p.getLocation(), 2.5)) if (hit.add(e)) Spells.hit(e, p, SHADOW, 10);
                    });
                    Fx.effect(p, PotionEffectType.INVISIBILITY, 60, 0);
                    return true;
                }));

        r.add(Power.active("shadow_wave", "Shadow Wave", Material.BLACK_WOOL, C, 10,
                "A tide of shadows rolls forward and swallows your enemies.", p -> Spells.wave(p, SHADOW, 28, 6, 9, 1.2)));

        r.add(Power.active("umbra_bomb", "Umbra Bomb", Material.COAL_BLOCK, C, 12,
                "A heavy sphere of darkness that detonates where it lands.", p -> Spells.bolt(p, SHADOW, 1.1, 60, 1.2, 12, 5f)));

        r.add(Power.active("fear_aura", "Terror", Material.CARVED_PUMPKIN, C, 15,
                "Fill every enemy near you with terror: they flee, shaking, unable to fight back.", p -> {
                    for (LivingEntity e : Spells.enemiesNear(p, p.getLocation(), 18)) {
                        Fx.knock(e, p.getLocation(), 2, 0.5);
                        Fx.effect(e, PotionEffectType.WEAKNESS, 200, 3);
                        Fx.effect(e, PotionEffectType.MINING_FATIGUE, 200, 2);
                        if (e instanceof org.bukkit.entity.Mob m) m.setTarget(null);
                        if (e instanceof Player pl) Text.title(pl, "<dark_red>RUN", "", 0, 30, 10);
                    }
                    Fx.sound(p.getLocation(), Sound.ENTITY_WARDEN_ROAR, 3f, 1f);
                    return true;
                }));
    }

    @SuppressWarnings("unused")
    private static boolean online(Player p) { return Bukkit.getPlayer(p.getUniqueId()) != null; }
}
