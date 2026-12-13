package me.omnipotence.power;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import me.omnipotence.Items;
import me.omnipotence.OmnipotencePlugin;
import me.omnipotence.Text;
import net.kyori.adventure.text.event.ClickCallback;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The Omnipotent's power menu, built from Minecraft's native dialog screens:
 * Home → Category (every power with its icon, name and what it does) → Power (equip to a slot, cast, switch on/off).
 */
public final class PowerMenu implements Listener {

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

    private DialogBody text(String mini, int width) {
        return DialogBody.plainMessage(Text.mm(mini), width);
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

    private String status(PowerManager.State s, Power pw) {
        StringBuilder sb = new StringBuilder();
        int slot = slotOf(s, pw.id);
        if (slot >= 0) sb.append(" <aqua>[Key ").append(slot + 1).append("]");
        if (pw.isForm() && s.enabled.contains(pw.id)) sb.append(" <green>[ON]");
        return sb.toString();
    }

    // ---------------- screens ----------------

    public void open(Player p) {
        home(p);
    }

    public void home(Player p) {
        PowerManager.State s = god(p);
        if (s == null) return;
        List<DialogBody> body = new ArrayList<>();
        body.add(text("<rainbow><bold>✦ YOU ARE OMNIPOTENT ✦</bold></rainbow>", 300));
        body.add(text("<gray>Pick a category, choose a power, and put it in one of your <white>8 power slots<gray>. "
                + "Then hold the Scepter and press <yellow>F</yellow> <gray>for <white>Power Mode<gray>: keys <yellow>1-8</yellow> "
                + "<gray>fire your powers instantly. Press <yellow>F</yellow> <gray>again to get your hotbar back.", 300));
        StringBuilder lo = new StringBuilder("<white><bold>Your power slots</bold>\n");
        for (int i = 0; i < 8; i++) {
            Power pw = plugin.registry().get(s.loadout[i]);
            lo.append("<yellow>").append(i + 1).append(" ▸ ").append(pw == null ? "<dark_gray>empty" : pw.category.color + pw.name).append("\n");
        }
        body.add(text(lo.toString().trim(), 220));
        body.add(text("<gray>Forms switched on: <green>" + s.enabled.size() + " <dark_gray>• <gray>Powers: <yellow>" + plugin.registry().all().size(), 300));

        List<ActionButton> buttons = new ArrayList<>();
        for (Power.Category c : Power.Category.values()) {
            int n = visible(c).size();
            if (n == 0) continue;
            buttons.add(button(c.color + "<bold>" + c.display + "</bold> <gray>(" + n + ")", null, 150, pl -> category(pl, c)));
        }
        buttons.add(button("<yellow>Clear all slots", "<gray>Empty all 8 power slots", 150, pl -> {
            PowerManager.State st = plugin.powers().state(pl);
            if (st != null) java.util.Arrays.fill(st.loadout, null);
            plugin.powerBar().refresh(pl);
            home(pl);
        }));
        buttons.add(button("<red>Turn off all forms", "<gray>Switch every Form off", 150, pl -> {
            plugin.powers().disableAllPassives(pl);
            plugin.powerBar().refresh(pl);
            home(pl);
        }));
        show(p, "<rainbow>Omnipotence</rainbow>", body, buttons, button("<gray>Close", null, 100, pl -> { }), 2);
    }

    public void category(Player p, Power.Category c) {
        PowerManager.State s = god(p);
        if (s == null) return;
        List<Power> list = visible(c);
        List<DialogBody> body = new ArrayList<>();
        body.add(text(c.color + "<bold>" + c.display + "</bold> <gray>— every power is listed here. Use the buttons at the bottom to equip one.", 300));
        for (Power pw : list) {
            ItemStack icon = Items.powerIcon(pw, -1, pw.isForm() && s.enabled.contains(pw.id));
            String desc = c.color + "<bold>" + pw.name + "</bold>" + status(s, pw) + "\n<gray>" + pw.description
                    + (pw.isForm() ? " <dark_gray>(Form)" : " <dark_gray>(" + pw.cooldownTicks / 20 + "s)");
            body.add(DialogBody.item(icon).description(DialogBody.plainMessage(Text.mm(desc), 260)).showTooltip(true).width(16).height(16).build());
        }
        List<ActionButton> buttons = new ArrayList<>();
        for (Power pw : list) {
            String label = c.color + pw.name + status(s, pw);
            buttons.add(button(label, "<gray>" + pw.description, 150, pl -> power(pl, pw)));
        }
        show(p, c.color + c.display, body, buttons, button("<gray>« Back", null, 100, this::home), 2);
    }

    public void power(Player p, Power pw) {
        PowerManager.State s = god(p);
        if (s == null) return;
        int slot = slotOf(s, pw.id);
        boolean on = pw.isForm() && s.enabled.contains(pw.id);
        List<DialogBody> body = new ArrayList<>();
        String info = pw.category.color + "<bold>" + pw.name + "</bold>" + status(s, pw) + "\n<white>" + pw.description + "\n\n<dark_gray>"
                + pw.category.display + " • " + (pw.isForm() ? "Form — stays on until you switch it off" : "Cooldown: "
                + (long) (pw.cooldownTicks / 20.0 * plugin.powers().cooldownMultiplier(s)) + " seconds");
        body.add(DialogBody.item(Items.powerIcon(pw, -1, on)).description(DialogBody.plainMessage(Text.mm(info), 260))
                .showTooltip(false).width(32).height(32).build());
        body.add(text("<gray>Choose a slot for this power, then use it with that number key in Power Mode:", 300));

        List<ActionButton> buttons = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            final int idx = i;
            Power there = plugin.registry().get(s.loadout[i]);
            String label = (i == slot ? "<aqua><bold>" : "<yellow>") + "Slot " + (i + 1);
            String tip = there == null ? "<gray>Empty" : "<gray>Currently: <white>" + there.name;
            buttons.add(button(label, tip, 70, pl -> {
                PowerManager.State st = plugin.powers().state(pl);
                if (st == null) return;
                for (int k = 0; k < 8; k++) if (pw.id.equals(st.loadout[k])) st.loadout[k] = null;
                st.loadout[idx] = pw.id;
                plugin.powerBar().refresh(pl);
                pl.playSound(pl.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 1.4f);
                Text.actionBar(pl, "<white>" + pw.name + " <gray>→ key <yellow>" + (idx + 1));
                power(pl, pw);
            }));
        }
        if (pw.isForm()) {
            buttons.add(button(on ? "<red><bold>Switch OFF" : "<green><bold>Switch ON", null, 140, pl -> {
                plugin.powers().toggle(pl, pw);
                power(pl, pw);
            }));
        } else {
            buttons.add(button("<gold><bold>Use it now", "<gray>Closes the menu and casts it", 140, pl -> plugin.powers().cast(pl, pw.id)));
        }
        if (slot >= 0) {
            buttons.add(button("<gray>Remove from slot " + (slot + 1), null, 140, pl -> {
                PowerManager.State st = plugin.powers().state(pl);
                if (st != null) for (int k = 0; k < 8; k++) if (pw.id.equals(st.loadout[k])) st.loadout[k] = null;
                plugin.powerBar().refresh(pl);
                power(pl, pw);
            }));
        }
        show(p, pw.category.color + pw.name, body, buttons, button("<gray>« Back", null, 100, pl -> category(pl, pw.category)), 4);
    }
}
