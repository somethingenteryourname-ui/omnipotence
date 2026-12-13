package me.omnipotence;

import me.omnipotence.power.Power;
import me.omnipotence.power.PowerManager;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class OmniCommand implements TabExecutor {

    private static final List<String> SUBS = List.of("start", "stop", "status", "powers", "equip", "cast", "list", "tracker",
            "trials", "killer", "shards", "reset", "give", "completetrials", "reload", "help");
    private static final List<String> ADMIN = List.of("start", "stop", "reset", "give", "completetrials", "reload");

    private final OmnipotencePlugin plugin;

    public OmniCommand(OmnipotencePlugin plugin) {
        this.plugin = plugin;
    }

    private void help(CommandSender s) {
        Text.send(s, "<white>Commands:");
        boolean admin = s.hasPermission("omnipotence.admin");
        if (admin) {
            s.sendMessage(Text.mm("<yellow>/omni start [player]</yellow> <gray>- make a random (or chosen) online player Omnipotent"));
            s.sendMessage(Text.mm("<yellow>/omni stop</yellow> <gray>- end the event"));
            s.sendMessage(Text.mm("<yellow>/omni reset</yellow> <gray>- end everything and remove all shard powers"));
            s.sendMessage(Text.mm("<yellow>/omni give <scepter|sigil|killer> [player]</yellow> <gray>- testing items"));
            s.sendMessage(Text.mm("<yellow>/omni completetrials <player></yellow> <gray>- finish someone's trials (testing)"));
            s.sendMessage(Text.mm("<yellow>/omni reload</yellow> <gray>- reload the config"));
        }
        s.sendMessage(Text.mm("<yellow>/omni status</yellow> <gray>- who is the god"));
        s.sendMessage(Text.mm("<yellow>/omni tracker</yellow> <gray>- get a compass that points to the god"));
        s.sendMessage(Text.mm("<yellow>/omni powers</yellow> <gray>- open the power menu (Omnipotent only)"));
        s.sendMessage(Text.mm("<yellow>/omni equip <slot> <power></yellow> <gray>- put a power in slot 1-8 (Tab shows the names)"));
        s.sendMessage(Text.mm("<yellow>/omni list [category]</yellow> <gray>- list every power"));
        s.sendMessage(Text.mm("<yellow>/omni trials</yellow> <gray>- see the trials and how to forge the Omnipotent Killer"));
        s.sendMessage(Text.mm("<yellow>/omni killer</yellow> <gray>- choose your Killer ability"));
        s.sendMessage(Text.mm("<yellow>/omni shards</yellow> <gray>- see who got which power when the god fell"));
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) { help(s); return true; }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (ADMIN.contains(sub) && !s.hasPermission("omnipotence.admin")) {
            Text.send(s, "<red>You need to be an operator to do that.");
            return true;
        }
        EventManager ev = plugin.events();
        switch (sub) {
            case "start" -> {
                Player chosen = null;
                if (args.length > 1) {
                    chosen = Bukkit.getPlayerExact(args[1]);
                    if (chosen == null) { Text.send(s, "<red>That player isn't online."); return true; }
                }
                Player god = ev.start(chosen);
                if (god == null) Text.send(s, "<red>No eligible players are online.");
                else if (chosen == null) Text.send(s, "<gray>The dice were rolled... <white>" + Text.esc(god.getName()) + " <gray>is now Omnipotent.");
            }
            case "stop" -> {
                if (!ev.isActive()) { Text.send(s, "<gray>There is no Omnipotent right now."); return true; }
                ev.stop(true);
            }
            case "tracker", "compass" -> {
                if (!(s instanceof Player p)) { Text.send(s, "Players only."); return true; }
                plugin.presence().giveTracker(p);
                Text.send(p, "<gray>Hold the <rainbow>God Tracker</rainbow> <gray>to see where the Omnipotent is.");
            }
            case "status" -> {
                switch (ev.phase()) {
                    case ACTIVE -> {
                        Text.send(s, "<rainbow>" + Text.esc(ev.omnipotentName()) + "</rainbow> <gray>is Omnipotent, and has been for <yellow>" + ev.reignText()
                                + "<gray>. They stay a god until someone slays them with the Omnipotent Killer.");
                        s.sendMessage(Text.mm("<gray>Godslayer Sigil: " + (ev.sigilCrafted() ? "<green>crafted" : "<red>not crafted")
                                + " <dark_gray>| <gray>Omnipotent Killer: " + (ev.killerForged() ? "<green>forged" : "<red>not forged")));
                    }
                    case SHATTERED -> Text.send(s, "<light_purple>The god has fallen. Their power is shattered across the server. <gray>(/omni shards)");
                    default -> Text.send(s, "<gray>Nobody is Omnipotent. An operator can start it with <yellow>/omni start");
                }
            }
            case "powers", "menu" -> {
                if (!(s instanceof Player p)) { Text.send(s, "Players only."); return true; }
                plugin.menu().open(p);
            }
            case "equip" -> {
                if (!(s instanceof Player p) || args.length < 3) { Text.send(s, "<red>Usage: /omni equip <1-8> <power>  (press Tab for power names)"); return true; }
                int slot;
                try { slot = Integer.parseInt(args[1]) - 1; } catch (NumberFormatException e) { Text.send(s, "<red>The slot must be a number from 1 to 8."); return true; }
                String id = args[2].toLowerCase(Locale.ROOT);
                if (plugin.menu().equip(p, slot, id)) {
                    Power pw = plugin.registry().get(id);
                    Text.send(p, "<green>" + pw.name + " <gray>is now on key <yellow>" + (slot + 1) + "<gray>.");
                } else {
                    Text.send(p, "<red>Couldn't do that. Use a slot 1-8 and a power name from Tab (you must be the Omnipotent).");
                }
            }
            case "cast" -> {
                if (!(s instanceof Player p) || args.length < 2) { Text.send(s, "<red>Usage: /omni cast <power id>"); return true; }
                plugin.powers().cast(p, args[1].toLowerCase(Locale.ROOT));
            }
            case "list" -> {
                Power.Category cat = null;
                if (args.length > 1) {
                    for (Power.Category c : Power.Category.values()) if (c.name().equalsIgnoreCase(args[1])) cat = c;
                }
                List<Power> list = plugin.registry().byCategory(cat);
                Text.send(s, "<white>" + list.size() + " powers" + (cat == null ? "" : " in " + cat.display) + ":");
                StringBuilder sb = new StringBuilder();
                Power.Category last = null;
                for (Power pw : list) {
                    if (pw.category != last) {
                        if (sb.length() > 0) { s.sendMessage(Text.mm(sb.toString())); sb.setLength(0); }
                        sb.append(pw.category.color).append("<bold>").append(pw.category.display).append(":</bold> <gray>");
                        last = pw.category;
                    }
                    sb.append("<hover:show_text:'<gray>").append(pw.description.replace("'", "")).append("<newline><dark_gray>id: ").append(pw.id).append("'>")
                            .append(pw.name).append("</hover>, ");
                }
                if (sb.length() > 0) s.sendMessage(Text.mm(sb.toString()));
            }
            case "trials" -> {
                if (!(s instanceof Player p)) { Text.send(s, "Players only."); return true; }
                plugin.trials().open(p);
            }
            case "killer" -> {
                if (!(s instanceof Player p)) { Text.send(s, "Players only."); return true; }
                if (!plugin.killer().holdsActiveKiller(p)) { Text.send(s, "<red>Hold the Omnipotent Killer first."); return true; }
                plugin.killer().openAbilities(p);
            }
            case "shards" -> {
                List<String> lines = new ArrayList<>();
                for (PowerManager.State st : plugin.powers().states().values()) {
                    if (st.shardPower == null) continue;
                    Power pw = plugin.registry().get(st.shardPower);
                    String name = Bukkit.getOfflinePlayer(st.id).getName();
                    lines.add("<white>" + Text.esc(name == null ? "?" : name) + " <gray>→ <light_purple>" + (pw == null ? st.shardPower : pw.name));
                }
                if (lines.isEmpty()) { Text.send(s, "<gray>Nobody holds a divine shard right now."); return true; }
                Text.send(s, "<light_purple>Divine Shards:");
                for (String l : lines) s.sendMessage(Text.mm(l));
            }
            case "reset" -> {
                ev.reset();
                plugin.killer().clearState();
                Text.send(s, "<green>Everything was reset. All powers and shards are gone.");
            }
            case "give" -> {
                if (args.length < 2) { Text.send(s, "<red>Usage: /omni give <scepter|sigil|killer> [player]"); return true; }
                Player target = args.length > 2 ? Bukkit.getPlayerExact(args[2]) : (s instanceof Player p ? p : null);
                if (target == null) { Text.send(s, "<red>Player not found."); return true; }
                switch (args[1].toLowerCase(Locale.ROOT)) {
                    case "scepter" -> Items.give(target, Items.scepter());
                    case "sigil" -> Items.give(target, Items.sigil());
                    case "killer" -> {
                        if (!ev.isActive()) { Text.send(s, "<red>Start an event first - the Killer only works during one."); return true; }
                        ItemStack hand = target.getInventory().getItemInMainHand();
                        ItemStack base = KillerManager.weapons().contains(hand.getType()) ? hand : new ItemStack(Material.NETHERITE_SWORD);
                        ItemStack killer = plugin.killer().makeKiller(base);
                        if (base == hand) target.getInventory().setItemInMainHand(killer);
                        else Items.give(target, killer);
                        ev.setKillerForged(true);
                    }
                    default -> { Text.send(s, "<red>Pick scepter, sigil or killer."); return true; }
                }
                Text.send(s, "<green>Given.");
            }
            case "completetrials" -> {
                if (args.length < 2) { Text.send(s, "<red>Usage: /omni completetrials <player>"); return true; }
                Player t = Bukkit.getPlayerExact(args[1]);
                if (t == null) { Text.send(s, "<red>Player not found."); return true; }
                if (!ev.isActive()) { Text.send(s, "<red>Trials only count during an event."); return true; }
                for (TrialManager.Trial tr : plugin.trials().trials()) plugin.trials().add(t, tr.id(), tr.amount());
                Text.send(s, "<green>Trials completed for " + Text.esc(t.getName()) + ".");
            }
            case "reload" -> {
                plugin.reloadConfig();
                plugin.trials().loadTrials();
                plugin.killer().registerRecipes();
                plugin.packSender().prepare();
                Text.send(s, "<green>Config reloaded.");
            }
            default -> help(s);
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            for (String sub : SUBS) if ((!ADMIN.contains(sub) || s.hasPermission("omnipotence.admin")) && sub.startsWith(args[0].toLowerCase(Locale.ROOT))) out.add(sub);
            return out;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (args.length == 2) {
            switch (sub) {
                case "start", "completetrials" -> { for (Player p : Bukkit.getOnlinePlayers()) out.add(p.getName()); }
                case "give" -> out.addAll(List.of("scepter", "sigil", "killer"));
                case "equip" -> out.addAll(List.of("1", "2", "3", "4", "5", "6", "7", "8"));
                case "cast" -> { for (Power pw : plugin.registry().all()) out.add(pw.id); }
                case "list" -> { for (Power.Category c : Power.Category.values()) out.add(c.name().toLowerCase(Locale.ROOT)); }
                default -> { }
            }
        } else if (args.length == 3 && sub.equals("equip")) {
            for (Power pw : plugin.registry().all()) out.add(pw.id);
        } else if (args.length == 3 && sub.equals("give")) {
            for (Player p : Bukkit.getOnlinePlayers()) out.add(p.getName());
        }
        String last = args[args.length - 1].toLowerCase(Locale.ROOT);
        out.removeIf(x -> !x.toLowerCase(Locale.ROOT).startsWith(last));
        return out;
    }
}
