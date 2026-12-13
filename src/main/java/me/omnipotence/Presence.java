package me.omnipotence;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Two things that make the god "felt":
 *  - the divine aura (halo, wings, rainbow sigil) that EVERYONE ELSE sees, but the god doesn't (so it never blocks their view)
 *  - the God Tracker compass that anyone can get with /omni tracker
 */
public final class Presence {

    private final OmnipotencePlugin plugin;
    private final Set<UUID> trackingNow = new HashSet<>();
    private long tick;

    public Presence(OmnipotencePlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        Bukkit.getScheduler().runTaskTimer(plugin, this::aura, 2L, 2L);
        Bukkit.getScheduler().runTaskTimer(plugin, this::trackers, 10L, 10L);
    }

    // ---------------- aura ----------------

    private void aura() {
        tick++;
        if (!plugin.getConfig().getBoolean("aura", true)) return;
        Player god = plugin.events().omnipotentPlayer();
        if (god == null || god.isDead() || god.getGameMode() == GameMode.SPECTATOR || god.hasPotionEffect(PotionEffectType.INVISIBILITY)) return;
        World w = god.getWorld();
        double s = Math.max(0.3, god.getHeight() / 1.8);
        Location base = god.getLocation();
        float yaw = (float) Math.toRadians(god.getBodyYaw());
        Vector fwd = new Vector(-Math.sin(yaw), 0, Math.cos(yaw));
        Vector right = new Vector(-fwd.getZ(), 0, fwd.getX());
        double t = tick / 20.0;

        java.util.List<Player> viewers = new java.util.ArrayList<>();
        for (Player v : w.getPlayers()) {
            if (v.equals(god) || v.getLocation().distanceSquared(base) > 72 * 72) continue;
            viewers.add(v);
        }
        if (viewers.isEmpty()) return;

        // halo above the head
        Location head = base.clone().add(0, 2.25 * s, 0);
        for (int i = 0; i < 16; i++) {
            double a = Math.PI * 2 * i / 16 + t;
            Location l = head.clone().add(Math.cos(a) * 0.42 * s, Math.sin(t * 2 + i) * 0.02, Math.sin(a) * 0.42 * s);
            send(viewers, l, i % 2 == 0 ? Color.fromRGB(255, 225, 110) : Fx.rainbow(t * 0.3 + i / 16.0), 0.9f);
        }

        // wings (flap slowly, faster while flying)
        double flapSpeed = god.isFlying() ? 6 : 2;
        double flap = Math.sin(t * flapSpeed) * 0.35;
        Location shoulder = base.clone().add(0, 1.35 * s, 0).add(fwd.clone().multiply(-0.32 * s));
        for (int side = -1; side <= 1; side += 2) {
            for (int row = 0; row < 3; row++) {
                for (int k = 1; k <= 11; k++) {
                    double u = k / 11.0;
                    double out = u * (1.9 - row * 0.35) * s;
                    double up = (Math.sin(u * Math.PI) * 0.75 - row * 0.32 - u * u * 0.4) * s;
                    double back = (u * 0.35 + flap * u) * s;
                    Location l = shoulder.clone()
                            .add(right.clone().multiply(side * out))
                            .add(fwd.clone().multiply(-back))
                            .add(0, up, 0);
                    Color c = u < 0.5 ? Color.fromRGB(255, 255, 255) : Fx.rainbow(t * 0.25 + u + row * 0.1);
                    send(viewers, l, c, 1.0f + (float) (0.3 * (1 - u)));
                }
            }
        }

        // rainbow sigil under the feet
        if (tick % 2 == 0) {
            for (int i = 0; i < 24; i++) {
                double a = Math.PI * 2 * i / 24 - t * 0.8;
                Location l = base.clone().add(Math.cos(a) * 1.1 * s, 0.05, Math.sin(a) * 1.1 * s);
                send(viewers, l, Fx.rainbow(i / 24.0 + t * 0.2), 0.9f);
            }
            for (int m = 0; m < 3; m++) {
                double a = t * 2 + m * Math.PI * 2 / 3;
                Location l = base.clone().add(Math.cos(a) * 0.8 * s, (0.4 + 0.6 * Math.sin(t * 3 + m)) * s + 0.6 * s, Math.sin(a) * 0.8 * s);
                for (Player v : viewers) v.spawnParticle(Particle.END_ROD, l, 1, 0, 0, 0, 0);
            }
        }
    }

    private void send(java.util.List<Player> viewers, Location l, Color c, float size) {
        Particle.DustOptions d = new Particle.DustOptions(c, size);
        for (Player v : viewers) v.spawnParticle(Particle.DUST, l, 1, 0, 0, 0, 0, d);
    }

    // ---------------- tracker ----------------

    public void giveTracker(Player p) {
        if (!Items.hasItem(p, Items::isTracker)) Items.give(p, Items.tracker());
    }

    private void trackers() {
        Player god = plugin.events().omnipotentPlayer();
        for (Player p : Bukkit.getOnlinePlayers()) {
            boolean holding = Items.isTracker(p.getInventory().getItemInMainHand()) || Items.isTracker(p.getInventory().getItemInOffHand());
            if (!holding) {
                if (trackingNow.remove(p.getUniqueId())) p.setCompassTarget(p.getWorld().getSpawnLocation());
                continue;
            }
            trackingNow.add(p.getUniqueId());
            if (!plugin.events().isActive()) {
                Text.actionBar(p, "<gray>There is no Omnipotent right now.");
                continue;
            }
            if (god == null) {
                Text.actionBar(p, "<gray>The Omnipotent <white>" + Text.esc(plugin.events().omnipotentName()) + " <gray>is offline.");
                continue;
            }
            if (god.equals(p)) {
                Text.actionBar(p, "<rainbow>You are the one being hunted.");
                continue;
            }
            if (!god.getWorld().equals(p.getWorld())) {
                String where = switch (god.getWorld().getEnvironment()) {
                    case NETHER -> "the Nether";
                    case THE_END -> "the End";
                    default -> "another world";
                };
                Text.actionBar(p, "<gray>The Omnipotent is in <light_purple>" + where + "<gray>.");
                continue;
            }
            p.setCompassTarget(god.getLocation());
            int dist = (int) god.getLocation().distance(p.getLocation());
            Text.actionBar(p, "<rainbow>✦</rainbow> <white>" + Text.esc(god.getName()) + " <gray>is <yellow>" + dist + " <gray>blocks away");
        }
    }
}
