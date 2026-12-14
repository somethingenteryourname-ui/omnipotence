package me.omnipotence;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.Item;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerExpChangeEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.inventory.FurnaceRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.util.Vector;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The event side of the Abilities page. */
public final class AbilityListener implements Listener {

    private final OmnipotencePlugin plugin;
    private Map<Material, ItemStack> smeltCache;
    private boolean breaking;

    public AbilityListener(OmnipotencePlugin plugin) {
        this.plugin = plugin;
    }

    private boolean has(Player p, String id) {
        return p != null && plugin.powers().has(p, id);
    }

    public void start() {
        // double jump: let the player "start flying" in mid-air, which we turn into a jump
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (!has(p, "double_jump") || has(p, "flight")) continue;
                if (p.getGameMode() != GameMode.SURVIVAL && p.getGameMode() != GameMode.ADVENTURE) continue;
                if (p.isOnGround() && !p.getAllowFlight()) p.setAllowFlight(true);
            }
        }, 5L, 5L);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDoubleJump(PlayerToggleFlightEvent e) {
        Player p = e.getPlayer();
        if (!e.isFlying() || !has(p, "double_jump") || has(p, "flight")) return;
        if (p.getGameMode() != GameMode.SURVIVAL && p.getGameMode() != GameMode.ADVENTURE) return;
        e.setCancelled(true);
        p.setAllowFlight(false);
        p.setFlying(false);
        Vector v = p.getLocation().getDirection().setY(0).multiply(0.6).setY(0.95);
        p.setVelocity(v);
        p.setFallDistance(0);
        p.getWorld().spawnParticle(Particle.CLOUD, p.getLocation(), 15, 0.3, 0.05, 0.3, 0.05);
        p.playSound(p.getLocation(), Sound.ENTITY_BREEZE_JUMP, 0.8f, 1.3f);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFall(EntityDamageEvent e) {
        if (e.getCause() == EntityDamageEvent.DamageCause.FALL && e.getEntity() instanceof Player p
                && (has(p, "no_fall") || has(p, "double_jump"))) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onTarget(EntityTargetLivingEntityEvent e) {
        if (e.getTarget() instanceof Player p && e.getEntity() instanceof Monster && has(p, "mob_ward")
                && Keys.tagOf(e.getEntity(), plugin.keys().minion) == null) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(PlayerDeathEvent e) {
        Player p = e.getEntity();
        if (!has(p, "keep_inventory")) return;
        e.setKeepInventory(true);
        e.getDrops().clear();
        e.setKeepLevel(true);
        e.setDroppedExp(0);
    }

    @EventHandler(ignoreCancelled = true)
    public void onXp(PlayerExpChangeEvent e) {
        if (has(e.getPlayer(), "xp_boost") && e.getAmount() > 0) e.setAmount(e.getAmount() * 3);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onMobDeath(EntityDeathEvent e) {
        Player k = e.getEntity().getKiller();
        if (k == null || !has(k, "lucky_loot") || e.getEntity() instanceof Player) return;
        List<ItemStack> extra = new ArrayList<>();
        for (ItemStack it : e.getDrops()) if (it != null) extra.add(it.clone());
        e.getDrops().addAll(extra);
        e.setDroppedExp(e.getDroppedExp() * 2);
    }

    // ---------------- blocks ----------------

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
    public void onDrops(BlockDropItemEvent e) {
        Player p = e.getPlayer();
        boolean smelt = has(p, "auto_smelt");
        boolean lucky = has(p, "lucky_loot");
        if (!smelt && !lucky) return;
        Material broke = e.getBlockState().getType();
        boolean ore = broke.name().endsWith("_ORE") || broke == Material.ANCIENT_DEBRIS;
        for (Item item : e.getItems()) {
            ItemStack is = item.getItemStack();
            if (smelt) {
                ItemStack out = smelted(is.getType());
                if (out != null) {
                    out.setAmount(Math.min(out.getMaxStackSize(), out.getAmount() * is.getAmount()));
                    is = out;
                }
            }
            if (lucky && ore) is.setAmount(Math.min(is.getMaxStackSize(), is.getAmount() * 2));
            item.setItemStack(is);
        }
        if (smelt) e.getBlock().getWorld().spawnParticle(Particle.FLAME, e.getBlock().getLocation().add(0.5, 0.5, 0.5), 8, 0.3, 0.3, 0.3, 0.02);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        if (breaking) return;
        Player p = e.getPlayer();
        Block start = e.getBlock();
        Material type = start.getType();

        if (has(p, "auto_replant") && start.getBlockData() instanceof Ageable crop && crop.getAge() == crop.getMaximumAge()
                && (type == Material.WHEAT || type == Material.CARROTS || type == Material.POTATOES || type == Material.BEETROOTS || type == Material.NETHER_WART)) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (start.getType().isAir()) {
                    start.setType(type);
                    start.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, start.getLocation().add(0.5, 0.3, 0.5), 5, 0.2, 0.1, 0.2, 0);
                }
            }, 2L);
        }

        boolean ore = (type.name().endsWith("_ORE") || type == Material.ANCIENT_DEBRIS) && has(p, "vein_miner");
        boolean log = Tag.LOGS.isTagged(type) && has(p, "tree_feller");
        if (!ore && !log) return;
        Set<Block> seen = new HashSet<>();
        ArrayDeque<Block> queue = new ArrayDeque<>();
        queue.add(start);
        seen.add(start);
        ItemStack tool = p.getInventory().getItemInMainHand();
        int broken = 0;
        breaking = true;
        try {
            while (!queue.isEmpty() && broken < 160) {
                Block b = queue.poll();
                for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) {
                    Block n = b.getRelative(x, y, z);
                    if (n.getType() != type || !seen.add(n)) continue;
                    queue.add(n);
                    if (has(p, "auto_smelt") || has(p, "lucky_loot")) p.breakBlock(n);
                    else n.breakNaturally(tool);
                    broken++;
                }
            }
        } finally {
            breaking = false;
        }
        if (log) start.getWorld().playSound(start.getLocation(), Sound.BLOCK_WOOD_BREAK, 1.5f, 0.6f);
    }
}
