package ru.millitarytheme.guns;

import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import ru.millitarytheme.MillitaryTheme;
import ru.millitarytheme.ProtectHook;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

public class Flamethrower implements Listener {

    private static final double RANGE = 5.0;
    private static final double CONE = 0.85;
    private static final double DAMAGE = 1.5;
    private static final long FIRE_INTERVAL = 2L;
    private static final long MIN_SHOT_MS = FIRE_INTERVAL * 50L - 10L;
    private static final String LOG_TAG = "#Flamethrower";

    private final NamespacedKey flameKey;
    private final NamespacedKey modelKey;
    private final MillitaryTheme plugin;
    private final Set<UUID> firing = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Long> lastShotMs = new ConcurrentHashMap<>();

    public Flamethrower(MillitaryTheme plugin) {
        this.plugin = plugin;
        this.flameKey = new NamespacedKey(plugin, "flamethrower_weapon");
        this.modelKey = new NamespacedKey("militarytheme", "flamethrower_model");
    }

    public void giveFlamethrower(Player player) {
        ItemStack bow = new ItemStack(Material.BOW);
        ItemMeta meta = bow.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§6Огнемёт");
            meta.setItemModel(modelKey);
            meta.getPersistentDataContainer().set(flameKey, PersistentDataType.BYTE, (byte) 1);
            bow.setItemMeta(meta);
        }
        player.getInventory().addItem(bow);
    }

    private boolean isFlamethrower(ItemStack item) {
        if (item == null || item.getType() != Material.BOW) return false;
        ItemMeta meta = item.getItemMeta();
        return meta != null && meta.getPersistentDataContainer().has(flameKey, PersistentDataType.BYTE);
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        if (!isFlamethrower(player.getInventory().getItemInMainHand())) return;

        Action action = event.getAction();
        if (action == Action.RIGHT_CLICK_AIR || action == Action.RIGHT_CLICK_BLOCK) {
            event.setCancelled(true);
            startFiring(player);
        } else if (action == Action.LEFT_CLICK_AIR || action == Action.LEFT_CLICK_BLOCK) {
            stopFiring(player);
        }
    }

    private void startFiring(Player player) {
        UUID id = player.getUniqueId();
        if (!firing.add(id)) return;

        player.getScheduler().runAtFixedRate(plugin, task -> {
            if (!player.isOnline()
                    || !firing.contains(id)
                    || !isFlamethrower(player.getInventory().getItemInMainHand())) {
                firing.remove(id);
                task.cancel();
                return;
            }
            long now = System.currentTimeMillis();
            Long prev = lastShotMs.get(id);
            if (prev != null && (now - prev) < MIN_SHOT_MS) {
                return;
            }
            lastShotMs.put(id, now);
            spitFire(player);
        }, () -> firing.remove(id), 1L, FIRE_INTERVAL);
    }

    private void stopFiring(Player player) {
        firing.remove(player.getUniqueId());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        firing.remove(id);
        lastShotMs.remove(id);
    }

    private void spitFire(Player player) {
        World world = player.getWorld();
        Location eye = player.getEyeLocation();
        Vector dir = eye.getDirection().normalize();

        RayTraceResult wallHit = world.rayTraceBlocks(eye, dir, RANGE, FluidCollisionMode.NEVER, true);
        double effectiveRange = (wallHit != null)
                ? Math.min(RANGE, wallHit.getHitPosition().distance(eye.toVector()))
                : RANGE;

        for (double d = 0.5; d <= effectiveRange; d += 0.4) {
            Location point = eye.clone().add(dir.clone().multiply(d));
            world.spawnParticle(Particle.FLAME, point, 4, 0.12, 0.12, 0.12, 0.01);
            world.spawnParticle(Particle.SMOKE, point, 1, 0.08, 0.08, 0.08, 0.01);
        }

        for (double d = 0.8; d <= effectiveRange; d += 0.6) {
            Location point = eye.clone().add(dir.clone().multiply(d));
            Block block = point.getBlock();
            Material type = block.getType();

            if (!type.isAir() && type != Material.FIRE) {
                break;
            }
            if (type == Material.FIRE) continue;
            if (!ProtectHook.canBuild(block.getLocation(), player)) continue;

            BlockData oldData = block.getBlockData();
            block.setType(Material.FIRE);

            if (plugin.getRollback() != null) {
                try {
                    plugin.getRollback().addLog(
                            LOG_TAG,
                            world.getName(),
                            block.getX(),
                            block.getY(),
                            block.getZ(),
                            oldData.getAsString(),
                            "minecraft:fire"
                    );
                } catch (Exception e) {
                    plugin.getLogger().log(Level.WARNING, "Не удалось записать огонь в откат", e);
                }
            }
        }

        for (Entity entity : world.getNearbyEntities(eye, effectiveRange, effectiveRange, effectiveRange)) {
            if (entity.equals(player)) continue;
            if (!(entity instanceof LivingEntity living)) continue;

            Vector toEntity = living.getEyeLocation().toVector().subtract(eye.toVector());
            double distSq = toEntity.lengthSquared();
            if (distSq > effectiveRange * effectiveRange || distSq < 0.01) continue;

            double dist = Math.sqrt(distSq);
            Vector toDir = toEntity.clone().normalize();
            if (toDir.dot(dir) < CONE) continue;

            RayTraceResult los = world.rayTraceBlocks(eye, toDir, dist, FluidCollisionMode.NEVER, true);
            if (los != null) continue;

            living.damage(DAMAGE, player);
            living.setFireTicks(Math.max(living.getFireTicks(), 80));
        }
    }
}
