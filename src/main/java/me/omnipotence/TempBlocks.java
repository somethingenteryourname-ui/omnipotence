package me.omnipotence;

import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/** Blocks that get put back the way they were after a while (ice prisons, cages, walls...). */
public final class TempBlocks {

    private record Entry(BlockData original, long restoreAt) {}

    private final Map<Location, Entry> blocks = new HashMap<>();

    public TempBlocks(OmnipotencePlugin plugin) {
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 10L, 10L);
    }

    /** Places a temporary block. Keeps the first original if the spot is already temporary. */
    public void set(Block b, BlockData data, int seconds) {
        if (b.getType() == org.bukkit.Material.BEDROCK || b.getType().getHardness() < 0) return;
        if (b.getState(false) instanceof org.bukkit.block.Container) return;
        Location key = b.getLocation();
        long at = System.currentTimeMillis() + seconds * 1000L;
        Entry old = blocks.get(key);
        BlockData original = old != null ? old.original() : b.getBlockData().clone();
        blocks.put(key, new Entry(original, Math.max(at, old != null ? old.restoreAt() : 0)));
        b.setBlockData(data, false);
    }

    public void set(Block b, org.bukkit.Material m, int seconds) {
        set(b, m.createBlockData(), seconds);
    }

    public boolean isTemp(Block b) {
        return blocks.containsKey(b.getLocation());
    }

    private void tick() {
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<Location, Entry>> it = blocks.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Location, Entry> e = it.next();
            if (e.getValue().restoreAt() <= now) {
                Location l = e.getKey();
                if (l.getWorld() != null && l.isChunkLoaded()) {
                    l.getBlock().setBlockData(e.getValue().original(), false);
                }
                it.remove();
            }
        }
    }

    public void restoreAll() {
        for (Map.Entry<Location, Entry> e : blocks.entrySet()) {
            Location l = e.getKey();
            if (l.getWorld() != null) l.getBlock().setBlockData(e.getValue().original(), false);
        }
        blocks.clear();
    }
}
