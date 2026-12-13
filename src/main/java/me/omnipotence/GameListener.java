package me.omnipotence;

import me.omnipotence.power.MovementPowers;
import me.omnipotence.power.Power;
import me.omnipotence.power.PowerManager;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.entity.AreaEffectCloud;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EvokerFangs;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.Item;
import org.bukkit.entity.LightningStrike;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.EntityResurrectEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.world.TimeSkipEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.FurnaceRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Reacts to game events: invincibility, the Killer's hits, passives that trigger on hits, items, joining... */
public final class GameListener implements Listener {

    private final OmnipotencePlugin plugin;
    private boolean inThorns;
    private boolean inVein;
    private Map<Material, ItemStack> smeltCache;

    public GameListener(OmnipotencePlugin plugin) {
        this.plugin = plugin;
    }

    private PowerManager powers() { return plugin.powers(); }
    private EventManager events() { return plugin.events(); }

    /** Works out which player is really behind a hit (projectiles, TNT, lightning, minions...). */
    private Player attackerOf(EntityDamageEvent e) {
        if (!(e instanceof EntityDamageByEntityEvent ed)) return null;
        Entity d = ed.getDamager();
        if (d instanceof Player p) return p;
        if (d instanceof Projectile pr && pr.getShooter() instanceof Player p) return p;
        if (d instanceof TNTPrimed t && t.getSource() instanceof Player p) return p;
        if (d instanceof LightningStrike ls && ls.getCausingPlayer() != null) return ls.getCausingPlayer();
        if (d instanceof AreaEffectCloud c && c.getSource() instanceof Player p) return p;
        if (d instanceof EvokerFangs f && f.getOwner() instanceof Player p) return p;
        String owner = Keys.tagOf(d, plugin.keys().minion);
        if (owner == null) owner = Keys.tagOf(d, plugin.keys().thrown);
        if (owner != null) {
            try { return Bukkit.getPlayer(UUID.fromString(owner)); } catch (IllegalArgumentException ignored) { }
        }
        return null;
    }

    // ---------------- damage ----------------

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof LivingEntity victim)) return;
        Player attacker = attackerOf(e);
        boolean killerHit = false;
        if (e instanceof EntityDamageByEntityEvent ed && attacker != null) {
            if (KillerManager.bypassing()) killerHit = true;
            else if (ed.getDamager() instanceof Player && plugin.killer().holdsActiveKiller(attacker)
                    && (e.getCause() == EntityDamageEvent.DamageCause.ENTITY_ATTACK || e.getCause() == EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK)) killerHit = true;
            else if (ed.getDamager() instanceof Projectile pr && plugin.killer().isKillerProjectile(pr)) killerHit = true;
        }

        if (victim instanceof Player vp) {
            PowerManager.State vs = powers().state(vp);
            boolean victimIsGod = events().isOmnipotent(vp);

            // your own powers never hurt you
            if (attacker != null && attacker.equals(vp) && vs != null && !killerHit) {
                e.setCancelled(true);
                return;
            }
            if (attacker != null && events().isOmnipotent(attacker) && !victimIsGod) {
                if (plugin.killer().isWarded(vp)) { e.setCancelled(true); return; }
                plugin.trials().onDivineHit(vp);
                if (plugin.killer().holdsActiveKiller(vp)) e.setDamage(e.getDamage() * 0.5);
            }
            // thorns works even while invincible
            if (attacker != null && !attacker.equals(vp) && !inThorns && powers().has(vp, "thorns_aura")
                    && e instanceof EntityDamageByEntityEvent && !killerHit) {
                inThorns = true;
                try { attacker.damage(Math.max(2, e.getDamage() * 0.75), vp); } finally { inThorns = false; }
                Fx.knock(attacker, vp.getLocation(), 1.2, 0.4);
                vp.getWorld().spawnParticle(Particle.CRIT, attacker.getLocation().add(0, 1, 0), 15, 0.3, 0.5, 0.3, 0.1);
            }
            if (victimIsGod) {
                if (attacker != null && !attacker.equals(vp)) plugin.trials().onHitGod(attacker);
                if (killerHit) {
                    if (!KillerManager.bypassing()) {
                        Player a = attacker;
                        Fx.later(1, () -> { if (vp.isOnline() && !vp.isDead()) plugin.killer().onKillerHit(vp, a); });
                    }
                    return;
                }
            }
            if (vs != null) {
                if (e.getCause() == EntityDamageEvent.DamageCause.FALL && powers().has(vp, "meteor_landing") && vp.getFallDistance() > 8) {
                    meteorLanding(vp, vp.getFallDistance());
                }
                if (powers().has(vp, "invincibility")) {
                    e.setCancelled(true);
                    return;
                }
                long now = System.currentTimeMillis();
                if (powers().has(vp, "rebirth") && !powers().isWounded(vp) && e.getFinalDamage() >= vp.getHealth()
                        && now - vs.lastRebirth > 60_000) {
                    e.setCancelled(true);
                    vs.lastRebirth = now;
                    AttributeInstance max = vp.getAttribute(Attribute.MAX_HEALTH);
                    vp.setHealth(max == null ? 20 : max.getValue());
                    Fx.effect(vp, PotionEffectType.RESISTANCE, 100, 3);
                    vp.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, vp.getLocation().add(0, 1, 0), 100, 0.5, 1, 0.5, 0.5);
                    Fx.sound(vp.getLocation(), Sound.ITEM_TOTEM_USE, 1f, 1f);
                    Text.actionBar(vp, "<gold><bold>REBIRTH</bold> <gray>(ready again in 60s)");
                    return;
                }
            }
        }

        // passives that trigger when YOU punch something
        if (attacker != null && e instanceof EntityDamageByEntityEvent ed && ed.getDamager().equals(attacker)
                && e.getCause() == EntityDamageEvent.DamageCause.ENTITY_ATTACK && powers().state(attacker) != null) {
            fists(attacker, victim, e);
        }
    }

    private void fists(Player p, LivingEntity v, EntityDamageEvent e) {
        PowerManager pm = powers();
        if (pm.has(p, "life_steal") && !pm.isWounded(p)) {
            AttributeInstance max = p.getAttribute(Attribute.MAX_HEALTH);
            p.setHealth(Math.min(max == null ? 20 : max.getValue(), p.getHealth() + e.getDamage() * 0.4));
            v.getWorld().spawnParticle(Particle.DAMAGE_INDICATOR, v.getLocation().add(0, 1, 0), 5, 0.3, 0.3, 0.3, 0.1);
        }
        if (pm.has(p, "knockback_fists")) {
            Fx.later(1, () -> v.setVelocity(Fx.dir(p).multiply(3.5).setY(1.2)));
        }
        if (pm.has(p, "flame_fists")) v.setFireTicks(200);
        if (pm.has(p, "frost_fists")) { v.setFreezeTicks(300); Fx.effect(v, PotionEffectType.SLOWNESS, 100, 3); }
        if (pm.has(p, "wither_fists")) Fx.effect(v, PotionEffectType.WITHER, 100, 2);
        if (pm.has(p, "lightning_fists")) Fx.lightning(v.getLocation(), p);
        if (pm.has(p, "explosive_fists")) {
            Location l = v.getLocation();
            Fx.later(1, () -> Fx.explode(l, 2.5f, false, p));
        }
    }

    private void meteorLanding(Player p, float fall) {
        Location c = p.getLocation();
        c.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, c, 2, 0.5, 0.2, 0.5, 0);
        c.getWorld().spawnParticle(Particle.BLOCK, c, 80, 2, 0.2, 2, 0, c.clone().subtract(0, 1, 0).getBlock().getBlockData());
        Fx.sound(c, Sound.ENTITY_GENERIC_EXPLODE, 2f, 0.6f);
        double radius = Math.min(12, 4 + fall / 6);
        for (LivingEntity e : Fx.nearby(c, radius, p)) { Fx.damage(e, Math.min(20, 4 + fall / 3), p); Fx.knock(e, c, 1.4, 0.7); }
        if (fall > 25 && Fx.destructionAllowed()) {
            for (Block b : Fx.sphere(c.clone().subtract(0, 2, 0), 3, false)) if (b.getY() < c.getBlockY() && Fx.breakable(b)) b.setType(Material.AIR, false);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onResurrect(EntityResurrectEvent e) {
        if (e.getEntity() instanceof Player p && events().isOmnipotent(p) && powers().isWounded(p)) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onRegain(EntityRegainHealthEvent e) {
        if (e.getEntity() instanceof Player p && events().isOmnipotent(p) && powers().isWounded(p)) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onTarget(EntityTargetLivingEntityEvent e) {
        LivingEntity t = e.getTarget();
        if (t == null) return;
        String owner = Keys.tagOf(e.getEntity(), plugin.keys().minion);
        if (owner != null) {
            if (owner.equals(t.getUniqueId().toString()) || owner.equals(Keys.tagOf(t, plugin.keys().minion))) {
                e.setCancelled(true);
                return;
            }
        }
        if (t instanceof Player p && e.getEntity() instanceof Monster && powers().has(p, "mob_ward")) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntityDeath(EntityDeathEvent e) {
        Player k = e.getEntity().getKiller();
        if (k != null && powers().has(k, "soul_harvest")) {
            Fx.quietEffect(k, PotionEffectType.ABSORPTION, 600, 2);
            e.setDroppedExp(e.getDroppedExp() * 3 + 5);
            k.getWorld().spawnParticle(Particle.SOUL, e.getEntity().getLocation().add(0, 1, 0), 15, 0.3, 0.5, 0.3, 0.05);
        }
    }

    // ---------------- dying ----------------

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerDeath(PlayerDeathEvent e) {
        Player p = e.getEntity();
        PowerManager.State s = powers().state(p);
        e.getDrops().removeIf(Items::isSpecial);
        if (s != null && powers().has(p, "eternal_possessions")) {
            e.setKeepInventory(true);
            e.getDrops().clear();
            e.setKeepLevel(true);
            e.setDroppedExp(0);
        }
        plugin.telekinesis().drop(p);
        MovementPowers.endAstral(p);
        if (events().isOmnipotent(p) && plugin.killer().killerHitRecently()) {
            Player slayer = plugin.killer().recentSlayer();
            Location where = p.getLocation();
            Fx.later(1, () -> events().shatter(slayer, where));
        }
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        if (powers().state(p) != null) Fx.later(2, () -> { if (p.isOnline()) powers().reapply(p); });
    }

    // ---------------- items ----------------

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Action a = e.getAction();
        if (a != Action.RIGHT_CLICK_AIR && a != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack it = e.getItem();
        if (it == null) return;
        Player p = e.getPlayer();
        if (Items.isScepter(it)) {
            e.setCancelled(true);
            PowerManager.State s = powers().state(p);
            if (s == null || !s.omnipotent) {
                Items.removeAll(p, Items::isScepter);
                return;
            }
            if (p.isSneaking()) plugin.menu().open(p);
            else if (s.selected != null) powers().cast(p, s.selected);
            return;
        }
        String shard = Items.shardPower(it);
        if (shard != null) {
            e.setCancelled(true);
            PowerManager.State s = powers().state(p);
            if (s == null || !shard.equals(s.shardPower)) {
                Items.removeAll(p, x -> Items.shardPower(x) != null);
                Text.actionBar(p, "<gray>The shard fades away...");
                return;
            }
            powers().cast(p, shard);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSwapScepter(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        ItemStack main = p.getInventory().getItemInMainHand();
        if (!Items.isSpecial(main) && !Items.isSpecial(p.getInventory().getItemInOffHand())) return;
        e.setCancelled(true);
        if (!Items.isScepter(main)) return;
        PowerManager.State s = powers().state(p);
        if (s == null || s.favorites.isEmpty()) {
            Text.actionBar(p, "<gray>No favorites yet. Right-click powers in the menu to add them.");
            return;
        }
        int idx = s.favorites.indexOf(s.selected);
        s.selected = s.favorites.get((idx + 1) % s.favorites.size());
        Power pw = plugin.registry().get(s.selected);
        Text.actionBar(p, "<yellow>★ <white>" + (pw == null ? s.selected : pw.name));
        p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.6f, 1.5f);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) {
        if (Items.isSpecial(e.getItemDrop().getItemStack())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onInvClick(InventoryClickEvent e) {
        InventoryType top = e.getView().getTopInventory().getType();
        if (top == InventoryType.CRAFTING || top == InventoryType.CREATIVE) return;
        if (!(e.getWhoClicked() instanceof Player p)) return;
        boolean special = Items.isSpecial(e.getCurrentItem()) || Items.isSpecial(e.getCursor())
                || (e.getHotbarButton() >= 0 && Items.isSpecial(p.getInventory().getItem(e.getHotbarButton())));
        if (special) e.setCancelled(true);
    }

    // ---------------- blocks ----------------

    @EventHandler(ignoreCancelled = true)
    public void onFallingLand(EntityChangeBlockEvent e) {
        if (!(e.getEntity() instanceof FallingBlock fb)) return;
        String owner = Keys.tagOf(fb, plugin.keys().boom);
        if (owner == null) return;
        Player p = null;
        try { p = Bukkit.getPlayer(UUID.fromString(owner)); } catch (IllegalArgumentException ignored) { }
        Location l = e.getBlock().getLocation().add(0.5, 0.5, 0.5);
        Player src = p;
        Fx.later(1, () -> Fx.explode(l, 3f, false, src));
    }

    @EventHandler(ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent e) {
        if (Fx.destructionAllowed()) return;
        Entity en = e.getEntity();
        boolean ours = Keys.tagged(en, plugin.keys().minion)
                || (en instanceof Projectile pr && pr.getShooter() instanceof Player pl && powers().state(pl) != null);
        if (ours) e.blockList().clear();
    }

    private ItemStack smelted(Material m) {
        if (smeltCache == null) {
            smeltCache = new HashMap<>();
            Iterator<Recipe> it = Bukkit.recipeIterator();
            while (it.hasNext()) {
                Recipe r = it.next();
                if (r instanceof FurnaceRecipe fr && fr.getInputChoice() instanceof RecipeChoice.MaterialChoice mc) {
                    for (Material in : mc.getChoices()) smeltCache.putIfAbsent(in, fr.getResult());
                }
            }
        }
        ItemStack r = smeltCache.get(m);
        return r == null ? null : r.clone();
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockDrops(BlockDropItemEvent e) {
        if (!powers().has(e.getPlayer(), "auto_smelt")) return;
        boolean any = false;
        for (Item item : e.getItems()) {
            ItemStack is = item.getItemStack();
            ItemStack out = smelted(is.getType());
            if (out == null) continue;
            out.setAmount(Math.min(out.getMaxStackSize(), out.getAmount() * is.getAmount()));
            item.setItemStack(out);
            any = true;
        }
        if (any) e.getBlock().getWorld().spawnParticle(Particle.FLAME, e.getBlock().getLocation().add(0.5, 0.5, 0.5), 8, 0.3, 0.3, 0.3, 0.02);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        if (inVein) return;
        Player p = e.getPlayer();
        if (!powers().has(p, "vein_miner")) return;
        Block start = e.getBlock();
        Material type = start.getType();
        boolean ore = type.name().endsWith("_ORE") || type == Material.ANCIENT_DEBRIS;
        boolean log = Tag.LOGS.isTagged(type);
        if (!ore && !log) return;
        Set<Block> seen = new HashSet<>();
        ArrayDeque<Block> queue = new ArrayDeque<>();
        queue.add(start);
        seen.add(start);
        int broken = 0;
        ItemStack tool = p.getInventory().getItemInMainHand();
        inVein = true;
        try {
            while (!queue.isEmpty() && broken < 128) {
                Block b = queue.poll();
                for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) {
                    Block n = b.getRelative(x, y, z);
                    if (n.getType() != type || !seen.add(n)) continue;
                    queue.add(n);
                    n.breakNaturally(tool);
                    broken++;
                }
            }
        } finally {
            inVein = false;
        }
    }

    // ---------------- join / quit / time ----------------

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        events().onJoin(e.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        MovementPowers.endAstral(p);
        powers().onQuit(p);
        plugin.telekinesis().drop(p);
    }

    @EventHandler
    public void onTimeSkip(TimeSkipEvent e) {
        if (e.getSkipReason() != TimeSkipEvent.SkipReason.NIGHT_SKIP) return;
        Player god = events().omnipotentPlayer();
        boolean relevant = god != null ? god.getWorld().equals(e.getWorld()) : e.getWorld().equals(Bukkit.getWorlds().get(0));
        if (relevant) events().onNightSkip(e.getSkipAmount());
    }
}
