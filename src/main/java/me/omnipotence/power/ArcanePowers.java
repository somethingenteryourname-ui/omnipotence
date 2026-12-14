package me.omnipotence.power;

import me.omnipotence.Fx;
import me.omnipotence.OmnipotencePlugin;
import me.omnipotence.Text;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Vex;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;

import static me.omnipotence.power.Spells.ARCANE;

/** Spells, runes and pure magic. */
final class ArcanePowers {

    private ArcanePowers() {}

    static void register(PowerRegistry r) {
        var C = Power.Category.ARCANE;

        r.add(Power.active("arcane_missiles", "Arcane Missiles", Material.AMETHYST_SHARD, C, 6,
                "Eight homing missiles of pure magic.", p -> Spells.volley(p, ARCANE, 8, 0.3, 1.3, 6, 0.3)));

        r.add(Power.active("rune_circle", "Rune Circle", Material.ENCHANTING_TABLE, C, 15,
                "A glowing rune circle appears under your target, then erupts.", p -> {
                    Location t = Fx.ground(Fx.targetLoc(p, 80));
                    Spells.circle(t, ARCANE, 9, 40);
                    Fx.later(40, () -> { Spells.nova(p, t, ARCANE, 9, 16, 1.5); Spells.pillar(p, t, ARCANE, 1, 4, 0); });
                    return true;
                }));

        r.add(Power.active("arcane_beam", "Arcane Beam", Material.END_ROD, C, 10,
                "A beam of raw mana, 80 blocks long.", p -> Spells.ray(p, ARCANE, 80, 1.3, 18)));

        r.add(Power.active("mana_bomb", "Mana Bomb", Material.LAPIS_BLOCK, C, 12,
                "An unstable orb of mana that explodes on impact.", p -> Spells.bolt(p, ARCANE, 1.2, 70, 1, 12, 6f)));

        r.add(Power.active("hex", "Hex", Material.WITCH_SPAWN_EGG, C, 8,
                "Curse a creature with every weakness at once.", p -> Spells.curse(p, ARCANE, 60, 8, (e, pl) -> {
                    Fx.effect(e, PotionEffectType.SLOWNESS, 160, 2);
                    Fx.effect(e, PotionEffectType.WEAKNESS, 160, 2);
                    Fx.effect(e, PotionEffectType.NAUSEA, 160, 0);
                    Fx.effect(e, PotionEffectType.GLOWING, 160, 0);
                    Fx.effect(e, PotionEffectType.HUNGER, 160, 2);
                })));

        r.add(Power.active("spell_reflect", "Spell Reflect", Material.SHIELD, C, 20,
                "For 10 seconds every projectile that comes near you flies back at whoever shot it.", p -> {
                    Fx.repeat(200, 1, i -> {
                        if (i % 6 == 0) Spells.puff(p.getLocation().add(Math.cos(i * 0.3) * 1.5, 1, Math.sin(i * 0.3) * 1.5), ARCANE, 0.5, 1.5f, 2, 0.1);
                        for (Entity e : p.getNearbyEntities(5, 5, 5)) {
                            if (!(e instanceof Projectile pr) || p.equals(pr.getShooter())) continue;
                            Vector back = pr.getShooter() instanceof Entity s
                                    ? s.getLocation().add(0, 1, 0).toVector().subtract(e.getLocation().toVector()).normalize().multiply(e.getVelocity().length() + 0.5)
                                    : e.getVelocity().multiply(-1);
                            pr.setShooter(p);
                            e.setVelocity(back);
                            Spells.burst(e.getLocation(), ARCANE, 0.8);
                        }
                    });
                    return true;
                }));

        r.add(Power.active("arcane_orbs", "Arcane Orbs", Material.ENDER_PEARL, C, 12,
                "Six orbs of magic circle you, then fire at your enemies.", p -> Spells.orbitals(p, ARCANE, 6, 9)));

        r.add(Power.active("teleport_other", "Teleport Other", Material.CHORUS_FRUIT, C, 10,
                "Send a creature to a random spot 40 blocks away.", p -> Spells.curse(p, ARCANE, 50, 2, (e, pl) -> {
                    Location to = Fx.ground(Fx.randomAround(e.getLocation(), 40));
                    e.teleport(to);
                    Spells.burst(to.clone().add(0, 1, 0), ARCANE, 2);
                })));

        r.add(Power.active("runic_prison", "Runic Prison", Material.PURPLE_STAINED_GLASS, C, 15,
                "Lock a creature inside a cage of glowing runes for 8 seconds.", p -> Spells.curse(p, ARCANE, 50, 2, (e, pl) -> {
                    Block c = e.getLocation().getBlock();
                    for (int x = -2; x <= 2; x++) for (int y = -1; y <= 3; y++) for (int z = -2; z <= 2; z++) {
                        if (!(Math.abs(x) == 2 || Math.abs(z) == 2 || y == -1 || y == 3)) continue;
                        Block b = c.getRelative(x, y, z);
                        if (b.getType().isAir() || b.isReplaceable()) OmnipotencePlugin.get().tempBlocks().set(b, Material.PURPLE_STAINED_GLASS, 8);
                    }
                    Spells.circle(e.getLocation(), ARCANE, 2.5, 160);
                })));

        r.add(Power.active("levitation_field", "Levitation Field", Material.SHULKER_SHELL, C, 15,
                "A field where everything floats helplessly and takes magic damage.", p -> {
                    Location c = Fx.targetLoc(p, 60);
                    Fx.repeat(12, 10, i -> { for (LivingEntity e : Spells.enemiesNear(p, c, 10)) Fx.quietEffect(e, PotionEffectType.LEVITATION, 15, 1); });
                    return Spells.zone(p, c, ARCANE, 10, 6, 2, 0);
                }));

        r.add(Power.active("familiars", "Familiars", Material.ALLAY_SPAWN_EGG, C, 25,
                "Summon four magical familiars to fight for you.", p -> {
                    for (int i = 0; i < 4; i++) SummonPowers.minion(Vex.class, p.getLocation().add(0, 2, 0), p, 40, v -> v.customName(Text.mm("<light_purple>Familiar")));
                    Spells.burst(p.getLocation().add(0, 2, 0), ARCANE, 2);
                    return true;
                }));

        r.add(Power.active("empowerment", "Arcane Empowerment", Material.ENCHANTED_BOOK, C, 40,
                "Overflow with magic: strength, speed and haste for 20 seconds.", p -> {
                    Fx.effect(p, PotionEffectType.STRENGTH, 400, 2);
                    Fx.effect(p, PotionEffectType.SPEED, 400, 1);
                    Fx.effect(p, PotionEffectType.HASTE, 400, 2);
                    Fx.repeat(100, 4, i -> p.getWorld().spawnParticle(Particle.ENCHANT, p.getLocation().add(0, 1, 0), 20, 0.5, 1, 0.5, 1));
                    return true;
                }));

        r.add(Power.active("mana_storm", "Mana Storm", Material.LAPIS_LAZULI, C, 25,
                "Magic rains from the sky over a huge area.", p -> Spells.rain(p, Fx.targetLoc(p, 100), ARCANE, 18, 45, 6)));

        r.add(Power.active("dispel", "Dispel", Material.MILK_BUCKET, C, 15,
                "Strip every effect from the enemies around you and stop all projectiles near you.", p -> {
                    for (LivingEntity e : Spells.enemiesNear(p, p.getLocation(), 20)) {
                        for (PotionEffect pe : new ArrayList<>(e.getActivePotionEffects())) e.removePotionEffect(pe.getType());
                        Spells.burst(e.getEyeLocation(), ARCANE, 1);
                    }
                    for (Entity e : p.getNearbyEntities(20, 20, 20)) if (e instanceof Projectile) e.remove();
                    Fx.sound(p.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, 2f, 1.5f);
                    return true;
                }));

        r.add(Power.active("glyph_traps", "Glyph Traps", Material.REDSTONE_TORCH, C, 20,
                "Lay three invisible magic traps. Any enemy who steps on one is blasted (lasts 30s).", p -> {
                    Location t = Fx.ground(Fx.targetLoc(p, 40));
                    List<Location> traps = new ArrayList<>();
                    for (int k = 0; k < 3; k++) traps.add(Fx.ground(Fx.randomAround(t, 5)));
                    boolean[] fired = new boolean[3];
                    Fx.repeat(300, 2, i -> {
                        for (int k = 0; k < 3; k++) {
                            if (fired[k]) continue;
                            Location l = traps.get(k);
                            if (i % 10 == 0) Fx.ring(l, 1.2, Particle.ENCHANT, 12);
                            if (!Spells.enemiesNear(p, l, 1.6).isEmpty()) {
                                fired[k] = true;
                                Spells.nova(p, l, ARCANE, 6, 14, 1.8);
                                Spells.pillar(p, l, ARCANE, 1, 2, 0);
                            }
                        }
                    });
                    return true;
                }));

        r.add(Power.active("arcane_nova", "Arcane Nova", Material.AMETHYST_BLOCK, C, 12,
                "A ring of pure magic explodes outward from you.", p -> Spells.nova(p, p.getLocation(), ARCANE, 16, 11, 1.5)));

        r.add(Power.active("sigil_binding", "Sigil of Binding", Material.CHAIN_COMMAND_BLOCK, C, 20,
                "A sigil that pulls every enemy into its center and holds them there.", p -> {
                    Location t = Fx.ground(Fx.targetLoc(p, 60));
                    Spells.circle(t, ARCANE, 8, 160);
                    return Spells.zone(p, t, ARCANE, 8, 8, 2, 0.4);
                }));

        r.add(Power.active("arcane_barrage", "Arcane Barrage", Material.PRISMARINE_CRYSTALS, C, 10,
                "Rapid-fire twenty bolts of magic at whatever you aim at.", p -> {
                    Fx.repeat(20, 2, i -> Spells.boltFrom(p, Fx.eye(p).add(Fx.dir(p)), Fx.dir(p).add(new Vector(Fx.rng().nextDouble(-0.05, 0.05), Fx.rng().nextDouble(-0.05, 0.05), Fx.rng().nextDouble(-0.05, 0.05))),
                            ARCANE, 2.2, 60, 0.2, 4, 0, 0));
                    return true;
                }));
    }
}
