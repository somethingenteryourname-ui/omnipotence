package me.omnipotence.power;

import me.omnipotence.Fx;
import me.omnipotence.Text;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static me.omnipotence.power.Power.Category.MOVEMENT;

public final class MovementPowers {

    private MovementPowers() {}

    private static final Map<UUID, Location> MARKS = new HashMap<>();
    private static final Map<UUID, GameMode> ASTRAL_MODE = new HashMap<>();
    private static final Map<UUID, Location> ASTRAL_BODY = new HashMap<>();

    /** Puts an astral-projecting player back in their body (on quit, end, or shutdown). */
    public static void endAstral(Player p) {
        GameMode gm = ASTRAL_MODE.remove(p.getUniqueId());
        Location body = ASTRAL_BODY.remove(p.getUniqueId());
        if (gm == null) return;
        if (body != null) p.teleport(body);
        p.setGameMode(gm);
        p.getWorld().spawnParticle(Particle.REVERSE_PORTAL, p.getLocation().add(0, 1, 0), 60, 0.4, 0.8, 0.4, 0.1);
    }

    public static void endAllAstral() {
        for (UUID id : new HashSet<>(ASTRAL_MODE.keySet())) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) endAstral(p);
        }
    }

    private static void poof(Location l) {
        l.getWorld().spawnParticle(Particle.PORTAL, l.clone().add(0, 1, 0), 60, 0.4, 0.8, 0.4, 0.5);
        Fx.sound(l, Sound.ENTITY_ENDERMAN_TELEPORT, 1.5f, 1f);
    }

    private static Location safeAbove(Location l) {
        Location g = Fx.ground(l);
        g.setDirection(l.getDirection());
        return g;
    }

    static void register(PowerRegistry r) {

        r.add(Power.active("teleport", "Teleport", Material.ENDER_PEARL, MOVEMENT, 1,
                "Teleport anywhere you can see (up to 250 blocks).", p -> {
                    Block b = Fx.targetBlock(p, 250);
                    if (b == null) return false;
                    Location to = b.getLocation().add(0.5, 1, 0.5);
                    to.setDirection(p.getLocation().getDirection());
                    poof(p.getLocation());
                    p.teleport(to);
                    poof(to);
                    return true;
                }));

        r.add(Power.active("blink", "Blink", Material.CHORUS_FRUIT, MOVEMENT, 1,
                "Instantly blink 12 blocks forward, even through walls.", p -> {
                    Vector d = Fx.dir(p);
                    for (int i = 12; i >= 2; i--) {
                        Location to = p.getLocation().add(d.clone().multiply(i));
                        if (!to.getBlock().getType().isSolid() && !to.clone().add(0, 1, 0).getBlock().getType().isSolid()) {
                            poof(p.getLocation());
                            to.setDirection(p.getLocation().getDirection());
                            p.teleport(to);
                            return true;
                        }
                    }
                    return false;
                }));

        r.add(Power.active("dash", "Dash", Material.FEATHER, MOVEMENT, 1,
                "Dash forward at incredible speed.", p -> {
                    p.setVelocity(Fx.dir(p).multiply(3.2).setY(Math.max(0.3, Fx.dir(p).getY() * 3.2)));
                    Fx.sound(p.getLocation(), Sound.ENTITY_BREEZE_JUMP, 2f, 1f);
                    Fx.repeat(10, 1, i -> Fx.dust(p.getLocation().add(0, 1, 0), Fx.rainbow(i / 10.0), 1.5f, 4, 0.3));
                    return true;
                }));

        r.add(Power.active("rocket", "Rocket Launch", Material.FIREWORK_ROCKET, MOVEMENT, 3,
                "Blast yourself 80 blocks into the sky.", p -> {
                    p.setVelocity(new Vector(0, 6, 0));
                    Fx.sound(p.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 3f, 0.5f);
                    Fx.repeat(25, 1, i -> {
                        p.getWorld().spawnParticle(Particle.FIREWORK, p.getLocation(), 8, 0.2, 0.2, 0.2, 0.05);
                        p.getWorld().spawnParticle(Particle.FLAME, p.getLocation(), 4, 0.2, 0.2, 0.2, 0.02);
                    });
                    return true;
                }));

        r.add(Power.active("lightning_dash", "Lightning Dash", Material.LIGHTNING_ROD, MOVEMENT, 4,
                "Become lightning and zip forward, shocking everything you pass.", p -> {
                    Set<LivingEntity> hit = new HashSet<>();
                    Vector d = Fx.dir(p);
                    Fx.repeat(8, 1, i -> {
                        Location l = p.getLocation();
                        p.setVelocity(d.clone().multiply(2.5));
                        l.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, l.clone().add(0, 1, 0), 30, 0.4, 0.8, 0.4, 0.2);
                        if (i % 3 == 0) l.getWorld().strikeLightningEffect(l);
                        for (LivingEntity e : Fx.nearby(l, 3, p)) if (hit.add(e)) Fx.damage(e, 10, p);
                    });
                    return true;
                }));

        r.add(Power.active("swap", "Swap", Material.COMPASS, MOVEMENT, 3,
                "Swap places with any creature or player you look at.", p -> {
                    LivingEntity e = Fx.targetEntity(p, 100);
                    if (e == null) return false;
                    Location a = p.getLocation(), b = e.getLocation();
                    poof(a);
                    poof(b);
                    p.teleport(b.setDirection(a.getDirection()));
                    e.teleport(a);
                    return true;
                }));

        r.add(Power.active("mark_recall", "Mark & Recall", Material.RECOVERY_COMPASS, MOVEMENT, 2,
                "First use marks this spot. Next use teleports you back to it.", p -> {
                    Location mark = MARKS.remove(p.getUniqueId());
                    if (mark == null) {
                        MARKS.put(p.getUniqueId(), p.getLocation());
                        Text.actionBar(p, "<aqua>Spot marked. Cast again to return.");
                        Fx.ring(p.getLocation(), 1.2, Particle.END_ROD, 20);
                        PowerManager.noCooldown();
                        return true;
                    }
                    poof(p.getLocation());
                    p.teleport(mark);
                    poof(mark);
                    return true;
                }));

        r.add(Power.active("astral_projection", "Astral Projection", Material.GHAST_TEAR, MOVEMENT, 30,
                "Leave your body as a spirit for 15 seconds, then snap back.", p -> {
                    if (ASTRAL_MODE.containsKey(p.getUniqueId())) { endAstral(p); return true; }
                    ASTRAL_MODE.put(p.getUniqueId(), p.getGameMode());
                    ASTRAL_BODY.put(p.getUniqueId(), p.getLocation());
                    p.setGameMode(GameMode.SPECTATOR);
                    Fx.sound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1f, 2f);
                    Text.actionBar(p, "<light_purple>You leave your body... (15s)");
                    UUID id = p.getUniqueId();
                    Fx.later(300, () -> { Player pl = Bukkit.getPlayer(id); if (pl != null) endAstral(pl); });
                    return true;
                }));

        r.add(Power.active("summon_all", "Summon All", Material.BELL, MOVEMENT, 60,
                "Teleport every player on the server to you.", p -> {
                    int i = 0;
                    var online = Bukkit.getOnlinePlayers();
                    for (Player o : online) {
                        if (o.equals(p)) continue;
                        double a = Math.PI * 2 * i++ / Math.max(1, online.size() - 1);
                        Location to = p.getLocation().add(Math.cos(a) * 4, 0, Math.sin(a) * 4);
                        to = safeAbove(to);
                        to.setDirection(p.getLocation().toVector().subtract(to.toVector()));
                        poof(o.getLocation());
                        o.teleport(to);
                        Text.title(o, "<rainbow><bold>SUMMONED", "<gray>by the Omnipotent", 5, 40, 10);
                    }
                    Fx.sound(p.getLocation(), Sound.BLOCK_BELL_USE, 3f, 0.5f);
                    return i > 0;
                }));

        r.add(Power.active("banish", "Banish", Material.END_PORTAL_FRAME, MOVEMENT, 20,
                "Send a creature or player 1,500+ blocks away.", p -> {
                    LivingEntity e = Fx.targetEntity(p, 80);
                    if (e == null) return false;
                    double a = Fx.rng().nextDouble() * Math.PI * 2;
                    double d = 1500 + Fx.rng().nextDouble() * 1000;
                    Location to = e.getLocation().add(Math.cos(a) * d, 0, Math.sin(a) * d);
                    to = safeAbove(to);
                    poof(e.getLocation());
                    e.teleport(to);
                    if (e instanceof Player pl) Text.title(pl, "<dark_purple><bold>BANISHED", "<gray>The Omnipotent sent you away", 5, 50, 10);
                    return true;
                }));
    }
}
