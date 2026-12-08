package ru.millitarytheme;

import org.bukkit.Bukkit;
import org.bukkit.ExplosionResult;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityExplodeEvent;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;

public final class ExplosionUtil {

    private static final Set<Material> PROTECTED_BLOCKS = EnumSet.of(
            Material.BEDROCK,
            Material.BARRIER,
            Material.END_PORTAL_FRAME,
            Material.END_PORTAL,
            Material.NETHER_PORTAL,
            Material.COMMAND_BLOCK,
            Material.CHAIN_COMMAND_BLOCK,
            Material.REPEATING_COMMAND_BLOCK,
            Material.STRUCTURE_BLOCK,
            Material.JIGSAW,
            Material.LIGHT,
            Material.OBSIDIAN,
            Material.CRYING_OBSIDIAN,
            Material.ANCIENT_DEBRIS,
            Material.RESPAWN_ANCHOR,
            Material.REINFORCED_DEEPSLATE
    );

    private ExplosionUtil() {
    }

    public static void makeCrater(MillitaryTheme plugin, Location center, int radius, int maxY, String tag) {
        makeCrater(plugin, center, radius, maxY, tag, null, null);
    }

    public static void makeCrater(
            MillitaryTheme plugin,
            Location center,
            int radius,
            int maxY,
            String tag,
            Player sourcePlayer,
            Entity sourceEntity
    ) {
        World world = center.getWorld();
        if (world == null || radius <= 0) return;

        int cx = center.getBlockX();
        int cy = center.getBlockY();
        int cz = center.getBlockZ();
        int minHeight = world.getMinHeight();
        int maxHeight = world.getMaxHeight() - 1;
        int r2 = radius * radius;

        Map<Long, List<int[]>> byChunk = new HashMap<>();
        for (int x = -radius; x <= radius; x++) {
            for (int y = -radius; y <= radius; y++) {
                if (maxY > 0 && y > maxY) continue;
                int wy = cy + y;
                if (wy < minHeight || wy > maxHeight) continue;

                for (int z = -radius; z <= radius; z++) {
                    if (x * x + y * y + z * z > r2) continue;
                    int wx = cx + x;
                    int wz = cz + z;
                    long chunkKey = ((long) (wx >> 4) << 32) | ((wz >> 4) & 0xFFFFFFFFL);
                    byChunk.computeIfAbsent(chunkKey, k -> new ArrayList<>()).add(new int[]{wx, wy, wz});
                }
            }
        }

        for (Map.Entry<Long, List<int[]>> entry : byChunk.entrySet()) {
            long chunkKey = entry.getKey();
            int chunkX = (int) (chunkKey >> 32);
            int chunkZ = (int) chunkKey;
            List<int[]> coords = entry.getValue();

            Bukkit.getRegionScheduler().execute(plugin, world, chunkX, chunkZ, () -> {
                List<Block> blocks = new ArrayList<>();
                for (int[] c : coords) {
                    Block block = world.getBlockAt(c[0], c[1], c[2]);
                    Material type = block.getType();
                    if (type.isAir() || PROTECTED_BLOCKS.contains(type)) continue;
                    if (!ProtectHook.canExplode(block.getLocation(), sourcePlayer)) continue;
                    blocks.add(block);
                }
                if (blocks.isEmpty()) return;

                if (sourceEntity != null) {
                    EntityExplodeEvent explodeEvent = new EntityExplodeEvent(
                            sourceEntity, center, blocks, (float) radius, ExplosionResult.DESTROY);
                    Bukkit.getPluginManager().callEvent(explodeEvent);
                    if (explodeEvent.isCancelled()) return;
                }

                for (Block block : blocks) {
                    Material type = block.getType();
                    if (type.isAir() || PROTECTED_BLOCKS.contains(type)) continue;
                    if (!ProtectHook.canExplode(block.getLocation(), sourcePlayer)) continue;

                    BlockData oldData = block.getBlockData();
                    block.setType(Material.AIR, false);

                    if (plugin.getRollback() != null) {
                        try {
                            plugin.getRollback().addLog(
                                    tag,
                                    world.getName(),
                                    block.getX(),
                                    block.getY(),
                                    block.getZ(),
                                    oldData.getAsString(),
                                    "minecraft:air"
                            );
                        } catch (Exception e) {
                            plugin.getLogger().log(Level.WARNING, "Не удалось записать взрыв в откат", e);
                        }
                    }
                }
            });
        }
    }
}
