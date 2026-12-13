package me.omnipotence.power;

import me.omnipotence.Fx;
import me.omnipotence.Items;
import me.omnipotence.Keys;
import me.omnipotence.OmnipotencePlugin;
import me.omnipotence.Text;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.Block;
import org.bukkit.entity.Boss;
import org.bukkit.entity.Chicken;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.entity.Rabbit;
import org.bukkit.entity.Sheep;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import static me.omnipotence.power.Power.Category.CONTROL;

final class ControlPowers {

    private ControlPowers() {}

    /** Adds a temporary attribute change to any creature. */
    static void tempAttr(LivingEntity e, Attribute a, String key, double amount, int seconds) {
        AttributeInstance ai = e.getAttribute(a);
        if (ai == null) return;
        NamespacedKey k = new NamespacedKey(OmnipotencePlugin.get(), key);
        ai.removeModifier(k);
        ai.addModifier(new AttributeModifier(k, amount, AttributeModifier.Operation.ADD_NUMBER));
        Fx.later(seconds * 20L, () -> {
            AttributeInstance again = e.getAttribute(a);
            if (again != null) again.removeModifier(k);
        });
    }

    private static void line(Location from, Location to, Color c) {
        Vector step = to.toVector().subtract(from.toVector()).multiply(1 / 20.0);
        Location l = from.clone();
        for (int i = 0; i < 20; i++) Fx.dust(l.add(step), c, 1f, 1, 0);
    }

    static void register(PowerRegistry r) {

        r.add(Power.active("mind_control", "Mind Control", Material.SCULK_SENSOR, CONTROL, 8,
                "Take over a mob's mind. It fights for you for a minute.", p -> {
                    LivingEntity e = Fx.targetEntity(p, 60);
                    if (!(e instanceof Mob m) || e instanceof Boss) return false;
                    NamespacedKey key = OmnipotencePlugin.get().keys().minion;
                    Keys.tag(m, key, p.getUniqueId().toString());
                    LivingEntity t = SummonPowers.nearestEnemy(m, p, 30);
                    m.setTarget(t);
                    line(Fx.eye(p), m.getEyeLocation(), Color.PURPLE);
                    m.getWorld().spawnParticle(Particle.WITCH, m.getEyeLocation(), 30, 0.3, 0.3, 0.3, 0);
                    Fx.sound(m.getLocation(), Sound.ENTITY_ILLUSIONER_CAST_SPELL, 2f, 1.4f);
                    Fx.later(1200, () -> { if (m.isValid()) { m.getPersistentDataContainer().remove(key); m.setTarget(null); } });
                    return true;
                }));

        r.add(Power.active("fear", "Aura of Fear", Material.SCULK_SHRIEKER, CONTROL, 12,
                "Every creature near you flees in terror.", p -> {
                    for (LivingEntity e : Fx.nearby(p.getLocation(), 25, p)) {
                        Fx.knock(e, p.getLocation(), 1.8, 0.4);
                        Fx.effect(e, PotionEffectType.DARKNESS, 160, 0);
                        Fx.effect(e, PotionEffectType.WEAKNESS, 160, 1);
                        if (e instanceof Mob m) m.setTarget(null);
                    }
                    Fx.sound(p.getLocation(), Sound.ENTITY_WARDEN_ROAR, 3f, 0.8f);
                    return true;
                }));

        r.add(Power.active("blind_all", "Eclipse", Material.BLACK_CONCRETE, CONTROL, 15,
                "Blind every creature within 50 blocks.", p -> {
                    for (LivingEntity e : Fx.nearby(p.getLocation(), 50, p)) Fx.effect(e, PotionEffectType.BLINDNESS, 200, 0);
                    Fx.sound(p.getLocation(), Sound.AMBIENT_CAVE, 3f, 0.5f);
                    return true;
                }));

        r.add(Power.active("wither_curse", "Wither Curse", Material.WITHER_SKELETON_SKULL, CONTROL, 6,
                "Curse a target with strong wither.", p -> {
                    LivingEntity e = Fx.targetEntity(p, 60);
                    if (e == null) return false;
                    Fx.effect(e, PotionEffectType.WITHER, 200, 2);
                    line(Fx.eye(p), e.getEyeLocation(), Color.BLACK);
                    Fx.sound(e.getLocation(), Sound.ENTITY_WITHER_AMBIENT, 1.5f, 1f);
                    return true;
                }));

        r.add(Power.active("shrink_ray", "Shrink Ray", Material.SPIDER_EYE, CONTROL, 6,
                "Shrink a target to a tiny size for 30 seconds.", p -> {
                    LivingEntity e = Fx.targetEntity(p, 60);
                    if (e == null) return false;
                    tempAttr(e, Attribute.SCALE, "omni_shrink", -0.7, 30);
                    line(Fx.eye(p), e.getEyeLocation(), Color.LIME);
                    Fx.sound(e.getLocation(), Sound.ENTITY_PUFFER_FISH_BLOW_OUT, 2f, 1.5f);
                    return true;
                }));

        r.add(Power.active("grow_ray", "Growth Ray", Material.SLIME_BLOCK, CONTROL, 6,
                "Make a target gigantic for 30 seconds.", p -> {
                    LivingEntity e = Fx.targetEntity(p, 60);
                    if (e == null) return false;
                    tempAttr(e, Attribute.SCALE, "omni_grow", 2.5, 30);
                    line(Fx.eye(p), e.getEyeLocation(), Color.ORANGE);
                    Fx.sound(e.getLocation(), Sound.ENTITY_PUFFER_FISH_BLOW_UP, 2f, 0.5f);
                    return true;
                }));

        r.add(Power.active("polymorph", "Polymorph", Material.WHITE_WOOL, CONTROL, 5,
                "Turn a mob into a harmless animal. Players get shrunk and slowed.", p -> {
                    LivingEntity e = Fx.targetEntity(p, 60);
                    if (e == null || e instanceof Boss) return false;
                    Location l = e.getLocation();
                    l.getWorld().spawnParticle(Particle.CLOUD, l.clone().add(0, 1, 0), 30, 0.4, 0.6, 0.4, 0.05);
                    Fx.sound(l, Sound.ENTITY_EVOKER_PREPARE_WOLOLO, 2f, 1.2f);
                    if (e instanceof Player pl) {
                        tempAttr(pl, Attribute.SCALE, "omni_poly", -0.6, 20);
                        Fx.effect(pl, PotionEffectType.SLOWNESS, 400, 1);
                        Fx.effect(pl, PotionEffectType.WEAKNESS, 400, 2);
                        Text.actionBar(pl, "<light_purple>You've been polymorphed!");
                        return true;
                    }
                    e.remove();
                    switch (Fx.rng().nextInt(3)) {
                        case 0 -> l.getWorld().spawn(l, Chicken.class);
                        case 1 -> l.getWorld().spawn(l, Sheep.class);
                        default -> l.getWorld().spawn(l, Rabbit.class);
                    }
                    return true;
                }));

        r.add(Power.active("disarm", "Disarm", Material.SHEARS, CONTROL, 10,
                "Rip the weapon out of a target's hands.", p -> {
                    LivingEntity e = Fx.targetEntity(p, 40);
                    if (e == null) return false;
                    EntityEquipment eq = e.getEquipment();
                    if (eq == null) return false;
                    ItemStack hand = eq.getItemInMainHand();
                    if (hand.getType().isAir()) return false;
                    if (Items.isKiller(hand)) {
                        Text.actionBar(p, "<red>The Omnipotent Killer cannot be torn away.");
                        if (e instanceof Player pl) Text.actionBar(pl, "<rainbow>Your weapon resisted the Omnipotent!");
                        return true;
                    }
                    eq.setItemInMainHand(null);
                    e.getWorld().dropItemNaturally(e.getLocation().add(0, 1, 0), hand).setVelocity(Fx.dir(p).multiply(-0.6).setY(0.4));
                    Fx.sound(e.getLocation(), Sound.ENTITY_ITEM_BREAK, 2f, 0.8f);
                    return true;
                }));

        r.add(Power.active("confuse", "Confusion", Material.PUFFERFISH, CONTROL, 6,
                "Make everyone near your target dizzy and slow.", p -> {
                    Location t = Fx.targetLoc(p, 60);
                    for (LivingEntity e : Fx.nearby(t, 8, p)) {
                        Fx.effect(e, PotionEffectType.NAUSEA, 200, 0);
                        Fx.effect(e, PotionEffectType.SLOWNESS, 120, 1);
                        if (e instanceof Mob m) m.setTarget(null);
                    }
                    t.getWorld().spawnParticle(Particle.WITCH, t, 60, 4, 1, 4, 0);
                    return true;
                }));

        r.add(Power.active("paralyze", "Paralyze", Material.COBWEB, CONTROL, 10,
                "Freeze a target completely for 6 seconds.", p -> {
                    LivingEntity e = Fx.targetEntity(p, 60);
                    if (e == null) return false;
                    if (e instanceof Mob m && !(e instanceof Boss)) {
                        m.setAI(false);
                        Fx.later(120, () -> { if (m.isValid()) m.setAI(true); });
                    }
                    Fx.effect(e, PotionEffectType.SLOWNESS, 120, 10);
                    Fx.effect(e, PotionEffectType.MINING_FATIGUE, 120, 3);
                    tempAttr(e, Attribute.JUMP_STRENGTH, "omni_para", -5, 6);
                    Fx.repeat(12, 10, i -> { if (e.isValid()) e.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, e.getLocation().add(0, 1, 0), 15, 0.3, 0.6, 0.3, 0); });
                    return true;
                }));

        r.add(Power.active("levitate_target", "Float", Material.FEATHER, CONTROL, 4,
                "Make a target float helplessly into the air.", p -> {
                    LivingEntity e = Fx.targetEntity(p, 60);
                    if (e == null) return false;
                    Fx.effect(e, PotionEffectType.LEVITATION, 120, 1);
                    return true;
                }));

        r.add(Power.active("life_drain", "Life Drain", Material.REDSTONE_BLOCK, CONTROL, 15,
                "Drain the life from everything around you to heal yourself.", p -> {
                    Fx.sound(p.getLocation(), Sound.ENTITY_ELDER_GUARDIAN_CURSE, 1.5f, 1.5f);
                    Fx.repeat(8, 8, i -> {
                        for (LivingEntity e : Fx.nearby(p.getLocation(), 12, p)) {
                            Fx.damage(e, 2, p);
                            line(e.getEyeLocation(), p.getEyeLocation(), Color.RED);
                            AttributeInstance max = p.getAttribute(Attribute.MAX_HEALTH);
                            if (!OmnipotencePlugin.get().powers().isWounded(p))
                                p.setHealth(Math.min(max == null ? 20 : max.getValue(), p.getHealth() + 1));
                        }
                    });
                    return true;
                }));

        r.add(Power.active("glass_cage", "Glass Cage", Material.GLASS, CONTROL, 10,
                "Trap a target in an unbreakable-looking glass cage (15s).", p -> {
                    LivingEntity e = Fx.targetEntity(p, 60);
                    if (e == null) return false;
                    Block c = e.getLocation().getBlock();
                    for (int x = -2; x <= 2; x++) for (int y = -1; y <= 3; y++) for (int z = -2; z <= 2; z++) {
                        boolean edge = Math.abs(x) == 2 || Math.abs(z) == 2 || y == -1 || y == 3;
                        if (!edge) continue;
                        Block b = c.getRelative(x, y, z);
                        if (b.getType().isAir() || b.isReplaceable()) OmnipotencePlugin.get().tempBlocks().set(b, Material.TINTED_GLASS, 15);
                    }
                    Fx.sound(e.getLocation(), Sound.BLOCK_GLASS_PLACE, 2f, 0.6f);
                    return true;
                }));

        r.add(Power.active("obsidian_tomb", "Obsidian Tomb", Material.CRYING_OBSIDIAN, CONTROL, 15,
                "Seal a target inside a dark obsidian tomb (10s).", p -> {
                    LivingEntity e = Fx.targetEntity(p, 60);
                    if (e == null) return false;
                    for (Block b : Fx.sphere(e.getLocation().add(0, 1, 0), 2, true)) {
                        if (b.getType().isAir() || b.isReplaceable()) OmnipotencePlugin.get().tempBlocks().set(b, Material.CRYING_OBSIDIAN, 10);
                    }
                    Fx.effect(e, PotionEffectType.DARKNESS, 200, 0);
                    Fx.sound(e.getLocation(), Sound.BLOCK_RESPAWN_ANCHOR_SET_SPAWN, 2f, 0.5f);
                    return true;
                }));

        r.add(Power.active("cleanse_area", "Purge", Material.TOTEM_OF_UNDYING, CONTROL, 30,
                "Destroy every hostile monster within 40 blocks.", p -> {
                    int n = 0;
                    for (LivingEntity e : Fx.nearby(p.getLocation(), 40, p)) {
                        if (!(e instanceof Monster) || e instanceof Boss) continue;
                        e.getWorld().strikeLightningEffect(e.getLocation());
                        e.setHealth(0);
                        n++;
                    }
                    Text.actionBar(p, "<yellow>Purged " + n + " monsters.");
                    return n > 0;
                }));
    }
}
