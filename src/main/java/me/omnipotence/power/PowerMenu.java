package me.omnipotence.power;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import me.omnipotence.OmnipotencePlugin;
import me.omnipotence.Text;
import net.kyori.adventure.text.event.ClickCallback;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The Omnipotent's power menu (Minecraft's native dialog screens). Everything is a big button:
 *
 *   Home:      [1 ▸ Annihilation Beam] [2 ▸ Earth Rip] ... [⚡ Use a power now]
 *   Category:  [Destruction] [Elements] ...
 *   List:      [Spirit Bomb — gather a giant ball of energy...]   ← one click puts it in the slot
 */
public final class PowerMenu implements Listener {

    /** slot 0-7 = "put the power in this slot", USE = "use it right now". */
    private static final int USE = -1;

    private final OmnipotencePlugin plugin;

    public PowerMenu(OmnipotencePlugin plugin) {
        this.plugin = plugin;
    }

    // ---------------- helpers ----------------

    private static final ClickCallback.Options OPTS = ClickCallback.Options.builder()
            .uses(ClickCallback.UNLIMITED_USES).lifetime(Duration.ofMinutes(15)).build();

    private DialogAction act(Consumer<Player> run) {
        return DialogAction.customClick((response, audience) -> {
            if (audience instanceof Player p) Bukkit.getScheduler().runTask(plugin, () -> { if (p.isOnline()) run.accept(p); });
        }, OPTS);
    }

    private ActionButton button(String label, String tooltip, int width, Consumer<Player> run) {
        return ActionButton.create(Text.mm(label), tooltip == null ? null : Text.mm(tooltip), width, act(run));
    }

    private void show(Player p, String title, List<DialogBody> body, List<ActionButton> buttons, ActionButton exit, int columns) {
        DialogBase base = DialogBase.builder(Text.mm(title))
                .canCloseWithEscape(true)
                .afterAction(DialogBase.DialogAfterAction.CLOSE)
                .body(body)
                .build();
        Dialog dialog = Dialog.create(b -> b.empty().base(base).type(DialogType.multiAction(buttons, exit, columns)));
        p.showDialog(dialog);
    }

    private DialogBody text(String mini) {
        return DialogBody.plainMessage(Text.mm(mini), 320);
    }

    private PowerManager.State god(Player p) {
        PowerManager.State s = plugin.powers().state(p);
        if (s == null || !s.omnipotent) {
            Text.send(p, "<red>Only the Omnipotent can open the power menu.");
            return null;
        }
        return s;
    }

    private int slotOf(PowerManager.State s, String id) {
        for (int i = 0; i < 8; i++) if (id.equals(s.loadout[i])) return i;
        return -1;
    }

    private List<Power> visible(Power.Category c) {
        List<Power> out = new ArrayList<>();
        for (Power pw : plugin.registry().byCategory(c)) if (!plugin.powers().isDisabledInConfig(pw.id)) out.add(pw);
        return out;
    }

    /** First part of a description, short enough to fit on a button. */
    private static String shortDesc(String d) {
        String s = d;
        int cut = s.indexOf(". ");
        if (cut > 0) s = s.substring(0, cut);
        if (s.endsWith(".")) s = s.substring(0, s.length() - 1);
        if (s.length() > 58) {
            int sp = s.lastIndexOf(' ', 55);
            s = s.substring(0, sp > 20 ? sp : 55) + "...";
        }
        return s;
    }

    private String tags(PowerManager.State s, Power pw) {
        StringBuilder sb = new StringBuilder();
        int slot = slotOf(s, pw.id);
        if (slot >= 0) sb.append(" <aqua>[").append(slot + 1).append("]");
        if (pw.isForm() && s.enabled.contains(pw.id)) sb.append(" <green>[ON]");
        return sb.toString();
    }

    // ---------------- screens ----------------

    public void open(Player p) {
        home(p);
    }

    /** Home: your 8 slots as big buttons. Click one to choose what goes in it. */
    public void home(Player p) {
        PowerManager.State s = god(p);
        if (s == null) return;
        List<DialogBody> body = List.of(
                text("<rainbow><bold>✦ YOU ARE OMNIPOTENT ✦</bold></rainbow>"),
                text("<white>Click a slot to choose a power for it.</white>\n<gray>Then hold the Scepter, press <yellow>F</yellow> <gray>for Power Mode and press "
                        + "<yellow>1-8</yellow> <gray>to use your powers. <yellow>F</yellow> <gray>again gives your hotbar back."));

        List<ActionButton> buttons = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            final int slot = i;
            Power pw = plugin.registry().get(s.loadout[i]);
            String label = "<yellow><bold>" + (i + 1) + "</bold> ▸ " + (pw == null ? "<dark_gray>empty - click to choose" : pw.category.color + pw.name + tags(s, pw));
            String tip = pw == null ? "<gray>Click to pick a power for slot " + (i + 1) : "<gray>" + pw.description + "\n<yellow>Click to change it";
            buttons.add(button(label, tip, 200, pl -> categories(pl, slot)));
        }
        buttons.add(button("<gold><bold>⚡ Use a power right now", "<gray>Pick any power and fire it straight away", 200, pl -> categories(pl, USE)));
        buttons.add(button("<gold><bold>✦ Switch Forms on/off", "<gray>Transformations like Titan, Inferno, Storm...", 200, pl -> list(pl, Power.Category.FORMS, USE)));
        buttons.add(button("<#ffd27a><bold>⛏ Abilities on/off", "<gray>Auto-smelt, vein miner, double jump, item magnet...", 200, pl -> list(pl, Power.Category.ABILITIES, USE)));
        buttons.add(button("<gray>Empty all slots", null, 200, pl -> {
            PowerManager.State st = plugin.powers().state(pl);
            if (st != null) java.util.Arrays.fill(st.loadout, null);
            plugin.powerBar().refresh(pl);
            home(pl);
        }));
        buttons.add(button("<gray>Turn off all Forms", null, 200, pl -> {
            plugin.powers().disableAllPassives(pl);
            plugin.powerBar().refresh(pl);
            home(pl);
        }));
        show(p, "<rainbow>Omnipotence</rainbow>", body, buttons, button("<gray>Close", null, 120, pl -> { }), 2);
    }

    /** Pick a category. */
    public void categories(Player p, int slot) {
        PowerManager.State s = god(p);
        if (s == null) return;
        String what = slot == USE ? "<white>What kind of power do you want to use?" : "<white>Choosing a power for <yellow>slot " + (slot + 1) + "<white>. Pick a category:";
        List<ActionButton> buttons = new ArrayList<>();
        for (Power.Category c : Power.Category.values()) {
            int n = visible(c).size();
            if (n == 0) continue;
            buttons.add(button(c.color + "<bold>" + c.display + "</bold> <gray>(" + n + ")", null, 160, pl -> list(pl, c, slot)));
        }
        if (slot != USE && s.loadout[slot] != null) {
            buttons.add(button("<red>Empty slot " + (slot + 1), null, 160, pl -> {
                PowerManager.State st = plugin.powers().state(pl);
                if (st != null) st.loadout[slot] = null;
                plugin.powerBar().refresh(pl);
                home(pl);
            }));
        }
        show(p, slot == USE ? "Use a power" : "Slot " + (slot + 1), List.of(text(what)), buttons,
                button("<gray>« Back", null, 120, this::home), 2);
    }

    /** Every power in a category: ONE CLICK picks it. */
    public void list(Player p, Power.Category c, int slot) {
        PowerManager.State s = god(p);
        if (s == null) return;
        String header = slot == USE
                ? (c == Power.Category.FORMS || c == Power.Category.ABILITIES ? "<white>Click one to switch it <green>on<white> or <red>off<white>." : "<white>Click a power to use it right now.")
                : "<white>Click a power to put it in <yellow>slot " + (slot + 1) + "<white>.";
        List<ActionButton> buttons = new ArrayList<>();
        for (Power pw : visible(c)) {
            String label = c.color + "<bold>" + pw.name + "</bold>" + tags(s, pw) + " <gray>— " + shortDesc(pw.description);
            String tip = "<white>" + pw.description + "\n<dark_gray>" + (pw.isForm() ? "Form (switch on/off)" : "Cooldown " + pw.cooldownTicks / 20 + "s");
            buttons.add(button(label, tip, 400, pl -> pick(pl, pw, c, slot)));
        }
        show(p, c.color + c.display, List.of(text(header)), buttons,
                button("<gray>« Back", null, 120, pl -> { if (slot == USE && (c == Power.Category.FORMS || c == Power.Category.ABILITIES)) home(pl); else categories(pl, slot); }), 1);
    }

    private void pick(Player p, Power pw, Power.Category from, int slot) {
        PowerManager.State s = plugin.powers().state(p);
        if (s == null) return;
        if (slot == USE) {
            if (pw.isForm()) {
                plugin.powers().toggle(p, pw);
                Text.actionBar(p, pw.name + ": " + (s.enabled.contains(pw.id) ? "<green><bold>ON" : "<red><bold>OFF"));
                list(p, from, USE);
            } else {
                plugin.powers().cast(p, pw.id);
            }
            return;
        }
        for (int k = 0; k < 8; k++) if (pw.id.equals(s.loadout[k])) s.loadout[k] = null;
        s.loadout[slot] = pw.id;
        plugin.powerBar().refresh(p);
        p.playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 1.4f);
        Text.title(p, "", pw.category.color + "<bold>" + pw.name + "</bold> <gray>→ key <yellow>" + (slot + 1), 0, 30, 10);
        home(p);
    }

    /** Chat-command version: /omni equip <slot> <power>. */
    public boolean equip(Player p, int slot, String id) {
        PowerManager.State s = plugin.powers().state(p);
        Power pw = plugin.registry().get(id);
        if (s == null || !s.omnipotent || pw == null || slot < 0 || slot > 7 || plugin.powers().isDisabledInConfig(id)) return false;
        for (int k = 0; k < 8; k++) if (pw.id.equals(s.loadout[k])) s.loadout[k] = null;
        s.loadout[slot] = pw.id;
        plugin.powerBar().refresh(p);
        return true;
    }
}
