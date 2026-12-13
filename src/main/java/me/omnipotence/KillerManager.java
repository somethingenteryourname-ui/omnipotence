package me.omnipotence;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.inventory.PrepareSmithingEvent;
import org.bukkit.event.inventory.SmithItemEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.SmithingInventory;
import org.bukkit.inventory.SmithingTransformRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** The Godslayer Sigil, the one-of-a-kind Omnipotent Killer weapon, and its wielder's abilities. */
public final class KillerManager implements Listener {

    public enum Ability {
        GODPIERCER("Godpiercer Beam", Material.END_ROD, 12, "A rainbow beam that pierces the Omnipotent's invincibility."),
        TETHER("Divine Tether", Material.LEAD, 20, "Yank the Omnipotent toward you and ground them (no flight for 6s)."),
        NULLIFY("Nullify", Material.BARRIER, 45, "Shut off ALL of the Omnipotent's passive powers for a while (25 blocks)."),
        DASH("Divine Dash", Material.FEATHER, 4, "Dash forward, briefly shielded."),
        WARD("Aegis Ward", Material.SHIELD, 30, "8 seconds of total immunity to the Omnipotent."),
        HUNT("Hunter's Sight", Material.SPYGLASS, 20, "Track the Omnipotent for 30s and make them glow.");

        public final String display;
        public final Material icon;
        public final int cooldown;
        public final String desc;

        Ability(String display, Material icon, int cooldown, String desc) {
            this.display = display;
            this.icon = icon;
            this.cooldown = cooldown;
            this.desc = desc;
        }
    }

    private static final class AbilityGui implements InventoryHolder {
        Inventory inv;
        @Override public Inventory getInventory() { return inv; }
    }

    private final OmnipotencePlugin plugin;
    private final Map<UUID, Ability> selected = new HashMap<>();
    private final Map<UUID, Map<Ability, Long>> cooldowns = new HashMap<>();
    private final Map<UUID, Long> wardUntil = new HashMap<>();
    private final Map<UUID, Long> huntUntil = new HashMap<>();
    private long groundedUntil;
    private long lastKillerHitAt;
    private UUID lastKillerHitter;
    private static boolean bypass;
    private long tick;

    public KillerManager(OmnipotencePlugin plugin) {
        this.plugin = plugin;
    }

    /** True while the plugin itself is dealing Killer damage (lets it through invincibility). */
    public static boolean bypassing() {
        return bypass;
    }

    // ---------------- recipes ----------------

    private Material additionMaterial() {
        Material m = Material.matchMaterial(plugin.getConfig().getString("killer.forge-addition", "NETHER_STAR"));
        return m == null || m == Material.NETHERITE_INGOT ? Material.NETHER_STAR : m;
    }

    /** Weapons the resource pack has a rainbow look for. */
    private static final Set<String> PACK_LOOKS = new HashSet<>(List.of(
            "wooden_sword", "stone_sword", "copper_sword", "iron_sword", "golden_sword", "diamond_sword", "netherite_sword",
            "wooden_axe", "stone_axe", "copper_axe", "iron_axe", "golden_axe", "diamond_axe", "netherite_axe",
            "mace", "bow", "crossbow"));

    private static List<Material> weaponCache;

    public static List<Material> weapons() {
        if (weaponCache != null) return weaponCache;
        List<Material> out = new ArrayList<>();
        for (Material m : Material.values()) {
            if (m.isLegacy() || !m.isItem()) continue;
            String n = m.name();
            if (n.endsWith("_SWORD") || n.endsWith("_AXE") || n.endsWith("_SPEAR") || m == Material.MACE
                    || m == Material.TRIDENT || m == Material.BOW || m == Material.CROSSBOW) out.add(m);
        }
        weaponCache = out;
        return out;
    }

    public void registerRecipes() {
        unregisterRecipes();
        ShapedRecipe sigil = new ShapedRecipe(plugin.keys().sigilRecipe, Items.sigil());
        sigil.shape("NSN", "EHE", "NTN");
        sigil.setIngredient('N', Material.NETHERITE_INGOT);
        sigil.setIngredient('S', Material.NETHER_STAR);
        sigil.setIngredient('E', Material.ECHO_SHARD);
        sigil.setIngredient('H', Material.HEART_OF_THE_SEA);
        sigil.setIngredient('T', Material.TOTEM_OF_UNDYING);
        Bukkit.addRecipe(sigil);

        ItemStack preview = new ItemStack(Material.NETHERITE_SWORD);
        ItemMeta pm = preview.getItemMeta();
        pm.displayName(Text.item("<rainbow><bold>Omnipotent Killer</bold></rainbow>"));
        preview.setItemMeta(pm);
        SmithingTransformRecipe forge = new SmithingTransformRecipe(plugin.keys().killerRecipe, preview,
                new RecipeChoice.MaterialChoice(Material.NETHERITE_UPGRADE_SMITHING_TEMPLATE),
                new RecipeChoice.MaterialChoice(weapons()),
                new RecipeChoice.MaterialChoice(additionMaterial()));
        Bukkit.addRecipe(forge);
    }

    public void unregisterRecipes() {
        Bukkit.removeRecipe(plugin.keys().sigilRecipe);
        Bukkit.removeRecipe(plugin.keys().killerRecipe);
    }

    // ---------------- the weapon ----------------

    public ItemStack makeKiller(ItemStack base) {
        ItemStack it = base.clone();
        it.setAmount(1);
        ItemMeta m = it.getItemMeta();
        String original = it.getType().name().toLowerCase().replace('_', ' ');
        m.displayName(Text.item("<rainbow><bold>✦ Omnipotent Killer ✦</bold></rainbow>"));
        m.lore(Text.lore(
                "<gray>Forged from a <white>" + original + "<gray>.",
                "<gray>The only weapon that can wound a god.",
                "",
                "<light_purple>• Pierces the Omnipotent's invincibility",
                "<light_purple>• Every hit stops them healing (Divine Wound)",
                "<light_purple>• Halves damage the Omnipotent does to you",
                "",
                "<yellow>Swap hands (F)</yellow> <gray>use selected ability",
                "<yellow>Sneak + F</yellow> <gray>choose an ability"));
        m.setEnchantmentGlintOverride(true);
        if (PACK_LOOKS.contains(it.getType().name().toLowerCase())) Items.model(m, "killer/" + it.getType().name().toLowerCase());
        Items.tooltip(m);
        m.setUnbreakable(true);
        m.addItemFlags(ItemFlag.HIDE_UNBREAKABLE);
        m.getPersistentDataContainer().set(plugin.keys().killer, PersistentDataType.BYTE, (byte) 1);
        Keys.setString(m, plugin.keys().killerEvent, plugin.events().eventId());
        it.setItemMeta(m);
        return it;
    }

    /** A Killer forged during the current event, while the event is running. */
    public boolean isActiveKiller(ItemStack it) {
        return Items.isKiller(it) && plugin.events().isActive()
                && plugin.events().eventId().equals(Keys.getString(it, plugin.keys().killerEvent));
    }

    public boolean holdsActiveKiller(Player p) {
        return isActiveKiller(p.getInventory().getItemInMainHand());
    }

    // ---------------- crafting gates ----------------

    @EventHandler
    public void onPrepareCraft(PrepareItemCraftEvent e) {
        Recipe r = e.getRecipe();
        if (!(r instanceof ShapedRecipe sr) || !sr.getKey().equals(plugin.keys().sigilRecipe)) return;
        if (!(e.getView().getPlayer() instanceof Player p) || !canCraftSigil(p, false)) e.getInventory().setResult(null);
    }

    private boolean canCraftSigil(Player p, boolean tell) {
        String why = null;
        if (!plugin.events().isActive()) why = "There is no Omnipotent right now.";
        else if (plugin.events().isOmnipotent(p)) why = "A god cannot forge its own end.";
        else if (plugin.events().sigilCrafted()) why = "The Godslayer Sigil has already been crafted. There can only be one.";
        else if (!plugin.trials().complete(p)) why = "You must complete every trial first. (/omni trials)";
        if (why != null && tell) Text.send(p, "<red>" + why);
        return why == null;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCraft(CraftItemEvent e) {
        Recipe r = e.getRecipe();
        if (!(r instanceof ShapedRecipe sr) || !sr.getKey().equals(plugin.keys().sigilRecipe)) return;
        if (!(e.getWhoClicked() instanceof Player p)) { e.setCancelled(true); return; }
        if (!canCraftSigil(p, true)) { e.setCancelled(true); return; }
        if (e.isShiftClick()) {
            e.setCancelled(true);
            Text.send(p, "<yellow>Click the Sigil normally (not shift-click) to take it.");
            return;
        }
        plugin.events().setSigilCrafted(true);
        Text.broadcast("<white>" + Text.esc(p.getName()) + " <gray>has crafted the <gradient:#ff4040:#ffd640:#40ff70:#40c8ff:#c040ff><bold>Godslayer Sigil</bold></gradient><gray>! No one else can ever craft it.");
        for (Player o : Bukkit.getOnlinePlayers()) o.playSound(o.getLocation(), Sound.BLOCK_END_PORTAL_SPAWN, 0.6f, 1.2f);
    }

    @EventHandler
    public void onPrepareSmith(PrepareSmithingEvent e) {
        SmithingInventory inv = e.getInventory();
        ItemStack tpl = inv.getInputTemplate();
        ItemStack base = inv.getInputEquipment();
        ItemStack add = inv.getInputMineral();
        if (Items.isSigil(tpl)) {
            boolean ok = base != null && weapons().contains(base.getType()) && !Items.isKiller(base)
                    && add != null && add.getType() == additionMaterial()
                    && plugin.events().isActive() && !plugin.events().killerForged()
                    && !(e.getView().getPlayer() instanceof Player p && plugin.events().isOmnipotent(p));
            e.setResult(ok ? makeKiller(base) : null);
            return;
        }
        Recipe r = inv.getRecipe();
        if (r instanceof SmithingTransformRecipe st && st.getKey().equals(plugin.keys().killerRecipe)) e.setResult(null);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSmith(SmithItemEvent e) {
        if (!Items.isSigil(e.getInventory().getInputTemplate())) return;
        if (!(e.getWhoClicked() instanceof Player p)) { e.setCancelled(true); return; }
        if (!plugin.events().isActive() || plugin.events().killerForged() || plugin.events().isOmnipotent(p)) {
            e.setCancelled(true);
            Text.send(p, "<red>The Omnipotent Killer cannot be forged right now.");
            return;
        }
        ItemStack result = e.getInventory().getResult();
        if (result == null || !Items.isKiller(result)) { e.setCancelled(true); return; }
        plugin.events().setKillerForged(true);
        Text.titleAll("<rainbow><bold>THE KILLER IS FORGED", "<white>" + Text.esc(p.getName()) + " <gray>now wields the <rainbow>Omnipotent Killer", 10, 80, 20);
        Text.broadcast("<white>" + Text.esc(p.getName()) + " <gray>forged the <rainbow><bold>Omnipotent Killer</bold></rainbow><gray>. The god can bleed.");
        for (Player o : Bukkit.getOnlinePlayers()) o.playSound(o.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.8f, 1.4f);
        Player god = plugin.events().omnipotentPlayer();
        if (god != null) Text.title(god, "<red><bold>BEWARE", "<gray>" + Text.esc(p.getName()) + " has forged the Omnipotent Killer", 10, 80, 20);
    }

    // ---------------- weapon protection ----------------

    @EventHandler
    public void onItemSpawn(ItemSpawnEvent e) {
        Item item = e.getEntity();
        if (Items.isKiller(item.getItemStack()) || Items.isSigil(item.getItemStack())) {
            item.setInvulnerable(true);
            item.setUnlimitedLifetime(true);
            item.setGlowing(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onItemDamage(EntityDamageEvent e) {
        if (e.getEntity() instanceof Item item && (Items.isKiller(item.getItemStack()) || Items.isSigil(item.getItemStack()))) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent e) {
        if (e.getEntity() instanceof Player p && plugin.events().isOmnipotent(p)
                && (Items.isKiller(e.getItem().getItemStack()) || Items.isSigil(e.getItem().getItemStack()))) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onLaunch(ProjectileLaunchEvent e) {
        if (!(e.getEntity().getShooter() instanceof Player p)) return;
        if (isActiveKiller(p.getInventory().getItemInMainHand()) || isActiveKiller(p.getInventory().getItemInOffHand())) {
            Keys.tag(e.getEntity(), plugin.keys().killerProjectile, p.getUniqueId().toString());
        }
    }

    public boolean isKillerProjectile(Projectile pr) {
        return Keys.tagged(pr, plugin.keys().killerProjectile) && plugin.events().isActive();
    }

    // ---------------- hitting the god ----------------

    /** Called (one tick later) whenever the Killer lands a hit on the Omnipotent. */
    public void onKillerHit(Player god, Player attacker) {
        lastKillerHitAt = System.currentTimeMillis();
        lastKillerHitter = attacker.getUniqueId();
        plugin.powers().wound(god, plugin.getConfig().getInt("killer.divine-wound-seconds", 8));
        trueDamage(god, plugin.getConfig().getDouble("killer.true-damage", 6), attacker);
        Location l = god.getLocation().add(0, 1, 0);
        Fx.repeat(6, 1, i -> Fx.rainbowRing(l, 0.6 + i * 0.25, 18, 1.4f));
        Fx.sound(l, Sound.ITEM_TRIDENT_THUNDER, 1f, 1.6f);
        Text.actionBar(god, "<red><bold>DIVINE WOUND</bold> <gray>— you can't heal!");
    }

    /** Damage that ignores armor, invincibility and regeneration. Credits the attacker with the kill. */
    public void trueDamage(LivingEntity victim, double amount, Player attacker) {
        if (victim.isDead()) return;
        if (victim instanceof Player god && plugin.events().isOmnipotent(god)) {
            lastKillerHitAt = System.currentTimeMillis();
            lastKillerHitter = attacker.getUniqueId();
            plugin.powers().wound(god, plugin.getConfig().getInt("killer.divine-wound-seconds", 8));
        }
        double hp = victim.getHealth();
        if (hp - amount <= 0.5) {
            bypass = true;
            try { victim.damage(10000, attacker); } finally { bypass = false; }
            if (!victim.isDead()) victim.setHealth(0);
        } else {
            victim.setHealth(hp - amount);
            victim.playHurtAnimation(0);
        }
    }

    /** If the Omnipotent just died, was it the Killer? Returns the slayer, or null. */
    public Player recentSlayer() {
        if (lastKillerHitter == null || System.currentTimeMillis() - lastKillerHitAt > 10_000) return null;
        return Bukkit.getPlayer(lastKillerHitter);
    }

    public boolean killerHitRecently() {
        return lastKillerHitter != null && System.currentTimeMillis() - lastKillerHitAt <= 10_000;
    }

    public boolean isWarded(Player p) {
        Long until = wardUntil.get(p.getUniqueId());
        return until != null && until > System.currentTimeMillis();
    }

    public boolean godGrounded() {
        return groundedUntil > System.currentTimeMillis();
    }

    @EventHandler(ignoreCancelled = true)
    public void onToggleFlight(PlayerToggleFlightEvent e) {
        if (e.isFlying() && godGrounded() && plugin.events().isOmnipotent(e.getPlayer())) {
            e.setCancelled(true);
            Text.actionBar(e.getPlayer(), "<red>You are tethered to the ground!");
        }
    }

    // ---------------- abilities ----------------

    @EventHandler(ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        ItemStack main = p.getInventory().getItemInMainHand();
        if (!Items.isKiller(main)) return;
        e.setCancelled(true);
        if (!isActiveKiller(main)) {
            Text.actionBar(p, "<gray>The Killer's power sleeps until a new god rises.");
            return;
        }
        if (p.isSneaking()) openAbilities(p);
        else cast(p, selected.getOrDefault(p.getUniqueId(), Ability.GODPIERCER));
    }

    public void openAbilities(Player p) {
        AbilityGui g = new AbilityGui();
        Inventory inv = Bukkit.createInventory(g, 9, Text.mm("<rainbow>Omnipotent Killer</rainbow> <dark_gray>Abilities"));
        g.inv = inv;
        Ability sel = selected.getOrDefault(p.getUniqueId(), Ability.GODPIERCER);
        for (Ability a : Ability.values()) {
            ItemStack it = new ItemStack(a.icon);
            ItemMeta m = it.getItemMeta();
            m.displayName(Text.item((a == sel ? "<aqua>[SELECTED] " : "") + "<light_purple><bold>" + a.display));
            m.lore(Text.lore("<gray>" + a.desc, "", "<dark_gray>Cooldown: " + a.cooldown + "s", "<yellow>Click to select"));
            if (a == sel) m.setEnchantmentGlintOverride(true);
            m.addItemFlags(ItemFlag.values());
            it.setItemMeta(m);
            inv.addItem(it);
        }
        p.openInventory(inv);
    }

    @EventHandler
    public void onAbilityClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof AbilityGui)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        int slot = e.getRawSlot();
        if (slot < 0 || slot >= Ability.values().length) return;
        Ability a = Ability.values()[slot];
        selected.put(p.getUniqueId(), a);
        p.closeInventory();
        Text.actionBar(p, "<light_purple>Selected: <white>" + a.display);
        p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.2f);
    }

    @EventHandler
    public void onAbilityDrag(InventoryDragEvent e) {
        if (e.getInventory().getHolder() instanceof AbilityGui) e.setCancelled(true);
    }

    private void cast(Player p, Ability a) {
        Map<Ability, Long> cds = cooldowns.computeIfAbsent(p.getUniqueId(), k -> new HashMap<>());
        long now = System.currentTimeMillis();
        Long until = cds.get(a);
        if (until != null && until > now) {
            Text.actionBar(p, "<gray>⏳ " + a.display + " ready in <yellow>" + String.format("%.1f", (until - now) / 1000.0) + "s");
            return;
        }
        Player god = plugin.events().omnipotentPlayer();
        boolean ok = switch (a) {
            case GODPIERCER -> godpiercer(p);
            case TETHER -> tether(p, god);
            case NULLIFY -> nullify(p, god);
            case DASH -> {
                p.setVelocity(Fx.dir(p).multiply(2.8).setY(Math.max(0.35, Fx.dir(p).getY() * 2.8)));
                Fx.effect(p, PotionEffectType.RESISTANCE, 30, 3);
                Fx.repeat(10, 1, i -> Fx.dust(p.getLocation().add(0, 1, 0), Fx.rainbow(i / 10.0), 1.5f, 4, 0.3));
                Fx.sound(p.getLocation(), Sound.ENTITY_BREEZE_JUMP, 1.5f, 1.2f);
                yield true;
            }
            case WARD -> {
                wardUntil.put(p.getUniqueId(), now + 8000);
                Fx.sound(p.getLocation(), Sound.ITEM_SHIELD_BLOCK, 2f, 0.6f);
                Fx.repeat(32, 5, i -> { if (p.isOnline()) Fx.rainbowRing(p.getLocation().add(0, 1, 0), 1.2, 20, 1.2f); });
                Text.actionBar(p, "<rainbow>Aegis Ward: the Omnipotent can't touch you for 8s");
                yield true;
            }
            case HUNT -> {
                if (god == null) yield false;
                huntUntil.put(p.getUniqueId(), now + 30000);
                Fx.effect(god, PotionEffectType.GLOWING, 600, 0);
                Text.actionBar(god, "<red>You are being hunted...");
                yield true;
            }
        };
        if (ok) cds.put(a, now + a.cooldown * 1000L);
        else Text.actionBar(p, "<gray>" + a.display + ": <red>the Omnipotent isn't in range");
    }

    private boolean godpiercer(Player p) {
        Fx.sound(p.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 2f, 1.8f);
        Fx.sound(p.getLocation(), Sound.ITEM_TRIDENT_RIPTIDE_3, 2f, 1f);
        Set<LivingEntity> hit = new HashSet<>();
        double beamDmg = plugin.getConfig().getDouble("killer.beam-damage", 10);
        Fx.beam(p, 60, 0.4, true, l -> {
            Fx.dust(l, Fx.rainbow(l.distance(p.getEyeLocation()) / 15.0), 1.6f, 2, 0.08);
            l.getWorld().spawnParticle(Particle.END_ROD, l, 1, 0, 0, 0, 0);
            for (LivingEntity e : Fx.nearby(l, 1.2, p)) {
                if (!hit.add(e)) continue;
                if (e instanceof Player g && plugin.events().isOmnipotent(g)) {
                    trueDamage(g, beamDmg, p);
                    Fx.sound(g.getLocation(), Sound.ITEM_TRIDENT_THUNDER, 1.5f, 1.4f);
                } else {
                    Fx.damage(e, 10, p);
                }
            }
        });
        return true;
    }

    private boolean tether(Player p, Player god) {
        if (god == null || !god.getWorld().equals(p.getWorld()) || god.getLocation().distance(p.getLocation()) > 40) return false;
        groundedUntil = System.currentTimeMillis() + 6000;
        god.setFlying(false);
        Vector v = p.getLocation().toVector().subtract(god.getLocation().toVector());
        god.setVelocity(v.normalize().multiply(Math.min(3, v.length() / 6)).setY(0.4));
        Location a = p.getEyeLocation(), b = god.getEyeLocation();
        Vector step = b.toVector().subtract(a.toVector()).multiply(1 / 30.0);
        Location cur = a.clone();
        for (int i = 0; i < 30; i++) Fx.dust(cur.add(step), Fx.rainbow(i / 30.0), 1.4f, 1, 0);
        Fx.sound(god.getLocation(), Sound.ENTITY_FISHING_BOBBER_RETRIEVE, 2f, 0.5f);
        Text.actionBar(god, "<red><bold>TETHERED</bold> <gray>— you can't fly for 6 seconds!");
        return true;
    }

    private boolean nullify(Player p, Player god) {
        if (god == null || !god.getWorld().equals(p.getWorld()) || god.getLocation().distance(p.getLocation()) > 25) return false;
        int secs = plugin.getConfig().getInt("killer.nullify-seconds", 8);
        plugin.powers().silence(god, secs);
        god.setFlying(false);
        god.getWorld().spawnParticle(Particle.SQUID_INK, god.getLocation().add(0, 1, 0), 60, 0.5, 1, 0.5, 0.05);
        Fx.sound(god.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, 2f, 0.5f);
        Text.title(god, "<red><bold>NULLIFIED", "<gray>Your passive powers are gone for " + secs + "s", 5, 40, 10);
        Text.broadcast("<white>" + Text.esc(p.getName()) + " <gray>nullified the Omnipotent's powers!");
        return true;
    }

    // ---------------- loop ----------------

    public void start() {
        Bukkit.getScheduler().runTaskTimer(plugin, this::loop, 3L, 3L);
    }

    private void loop() {
        tick++;
        long now = System.currentTimeMillis();
        Player god = plugin.events().omnipotentPlayer();
        for (Player p : Bukkit.getOnlinePlayers()) {
            ItemStack main = p.getInventory().getItemInMainHand();
            if (!Items.isKiller(main)) continue;
            String ev = Keys.getString(main, plugin.keys().killerEvent);
            if (plugin.events().isActive() && !plugin.events().eventId().equals(ev)) {
                p.getInventory().setItemInMainHand(null);
                Text.send(p, "<gray>Your old Omnipotent Killer crumbles to dust... a new god has risen, and a new weapon must be forged.");
                p.playSound(p.getLocation(), Sound.ENTITY_ITEM_BREAK, 1f, 0.5f);
                continue;
            }
            // rainbow shimmer around the weapon hand
            Vector fwd = p.getLocation().getDirection().setY(0);
            if (fwd.lengthSquared() < 0.001) fwd = new Vector(1, 0, 0);
            fwd.normalize();
            Location hand = p.getLocation().add(0, 1.1, 0)
                    .add(fwd.clone().multiply(0.45))
                    .add(new Vector(-fwd.getZ(), 0, fwd.getX()).multiply(0.4));
            Fx.dust(hand, Fx.rainbow(tick / 25.0), 0.8f, 2, 0.15);
            if (tick % 4 == 0) p.getWorld().spawnParticle(Particle.END_ROD, hand, 1, 0.1, 0.2, 0.1, 0.005);
            if (!isActiveKiller(main)) continue;
            if (tick % 7 == 0) {
                Fx.quietEffect(p, PotionEffectType.SPEED, 60, 0);
                Fx.quietEffect(p, PotionEffectType.RESISTANCE, 60, 0);
            }
            Long hunt = huntUntil.get(p.getUniqueId());
            if (hunt != null && hunt > now && god != null) {
                if (god.getWorld().equals(p.getWorld())) {
                    Vector to = god.getLocation().toVector().subtract(p.getLocation().toVector());
                    double dist = to.length();
                    double yawTo = Math.toDegrees(Math.atan2(-to.getX(), to.getZ()));
                    double diff = ((yawTo - p.getLocation().getYaw()) % 360 + 540) % 360 - 180;
                    String arrow = Math.abs(diff) < 22 ? "⬆" : Math.abs(diff) > 158 ? "⬇" : diff > 0 ? (diff < 90 ? "⬈" : "⬊") : (diff > -90 ? "⬉" : "⬋");
                    Text.actionBar(p, "<rainbow>" + arrow + "</rainbow> <white>" + Text.esc(god.getName()) + " <gray>" + (int) dist + " blocks");
                } else {
                    Text.actionBar(p, "<gray>The Omnipotent is in another dimension.");
                }
            }
        }
    }

    public void clearState() {
        wardUntil.clear();
        huntUntil.clear();
        groundedUntil = 0;
        lastKillerHitter = null;
    }
}
