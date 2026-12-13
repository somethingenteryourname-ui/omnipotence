package me.omnipotence;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.UUID;

/** Sends the Omnipotence resource pack to players when they join (so the custom looks work for everyone). */
public final class PackSender implements Listener {

    private static final UUID PACK_ID = UUID.nameUUIDFromBytes("omnipotence-pack".getBytes());

    private final OmnipotencePlugin plugin;
    private volatile byte[] hash;

    public PackSender(OmnipotencePlugin plugin) {
        this.plugin = plugin;
    }

    private String url() {
        return plugin.getConfig().getString("resource-pack.url", "https://github.com/somethingenteryourname-ui/omnipotence/releases/latest/download/Omnipotence-ResourcePack.zip").trim();
    }

    /** Downloads the pack once in the background to work out its SHA-1, so clients can cache it. */
    public void prepare() {
        hash = null;
        String url = url();
        if (url.isEmpty()) return;
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                HttpClient http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(Duration.ofSeconds(15)).build();
                HttpResponse<byte[]> res = http.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(60)).build(),
                        HttpResponse.BodyHandlers.ofByteArray());
                if (res.statusCode() != 200) {
                    plugin.getLogger().warning("Could not download the resource pack (HTTP " + res.statusCode() + "). It will be sent without a hash.");
                    return;
                }
                hash = MessageDigest.getInstance("SHA-1").digest(res.body());
                plugin.getLogger().info("Resource pack ready (" + res.body().length / 1024 + " KB).");
            } catch (Exception e) {
                plugin.getLogger().warning("Could not check the resource pack: " + e.getMessage());
            }
        });
    }

    public void send(Player p) {
        String url = url();
        if (url.isEmpty()) return;
        boolean required = plugin.getConfig().getBoolean("resource-pack.required", false);
        p.setResourcePack(PACK_ID, url, hash,
                Text.mm("<rainbow><bold>Omnipotence</bold></rainbow><gray> needs its resource pack for the power icons and the rainbow Killer."),
                required);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> { if (p.isOnline()) send(p); }, 20L);
    }
}
