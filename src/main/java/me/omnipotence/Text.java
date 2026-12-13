package me.omnipotence;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/** MiniMessage helpers. */
public final class Text {

    private static final MiniMessage MM = MiniMessage.miniMessage();

    private Text() {}

    public static Component mm(String s) {
        return MM.deserialize(s);
    }

    /** Item names/lore: no italics. */
    public static Component item(String s) {
        return MM.deserialize("<!i>" + s);
    }

    public static List<Component> lore(String... lines) {
        List<Component> out = new ArrayList<>();
        for (String l : lines) out.add(item(l));
        return out;
    }

    public static String prefix() {
        return OmnipotencePlugin.get().getConfig().getString("messages.prefix",
                "<gradient:#ff4fd8:#4fd2ff><bold>OMNIPOTENCE</bold></gradient> <dark_gray>»</dark_gray> ");
    }

    public static void send(org.bukkit.command.CommandSender to, String msg) {
        to.sendMessage(mm(prefix() + msg));
    }

    public static void broadcast(String msg) {
        Bukkit.getServer().sendMessage(mm(prefix() + msg));
    }

    public static void actionBar(Player p, String msg) {
        p.sendActionBar(mm(msg));
    }

    public static void title(Player p, String title, String sub, int fadeIn, int stay, int fadeOut) {
        p.showTitle(Title.title(mm(title), mm(sub), Title.Times.times(
                Duration.ofMillis(fadeIn * 50L), Duration.ofMillis(stay * 50L), Duration.ofMillis(fadeOut * 50L))));
    }

    public static void titleAll(String title, String sub, int fadeIn, int stay, int fadeOut) {
        for (Player p : Bukkit.getOnlinePlayers()) title(p, title, sub, fadeIn, stay, fadeOut);
    }

    /** Escapes a player name / free text so MiniMessage doesn't parse it. */
    public static String esc(String s) {
        return MM.escapeTags(s);
    }
}
