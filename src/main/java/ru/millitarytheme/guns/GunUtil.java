package ru.millitarytheme.guns;

import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Projectile;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.List;

public final class GunUtil {

    private static final List<String> WEAPON_KEYS = List.of(
            "ak_weapon",
            "pistol_weapon",
            "shotgun_weapon",
            "sniper_weapon",
            "rpg_weapon",
            "flamethrower_weapon"
    );

    private GunUtil() {
    }

    public static boolean isCustomWeapon(Plugin plugin, ItemStack item) {
        if (item == null || item.getType().isAir()) return false;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return false;
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        for (String keyName : WEAPON_KEYS) {
            if (pdc.has(new NamespacedKey(plugin, keyName), PersistentDataType.BYTE)) {
                return true;
            }
        }
        return false;
    }

    public static boolean hasAnyBulletKey(Plugin plugin, Projectile projectile) {
        PersistentDataContainer pdc = projectile.getPersistentDataContainer();
        for (String keyName : List.of("ak_weapon", "pistol_weapon", "shotgun_weapon", "sniper_weapon")) {
            if (pdc.has(new NamespacedKey(plugin, keyName), PersistentDataType.BYTE)) {
                return true;
            }
        }
        return false;
    }

    public static Location safeBulletSpawn(Location eye, Vector dir, double desiredOffset) {
        World world = eye.getWorld();
        if (world == null) return null;

        RayTraceResult hit = world.rayTraceBlocks(eye, dir, desiredOffset, FluidCollisionMode.NEVER, true);
        if (hit == null) {
            return eye.clone().add(dir.clone().multiply(desiredOffset));
        }

        double hitDist = hit.getHitPosition().distance(eye.toVector());
        if (hitDist <= 0.35) {
            return null;
        }
        return eye.clone().add(dir.clone().multiply(Math.max(0.1, hitDist - 0.15)));
    }

    public static void scheduleBulletCleanup(Plugin plugin, Projectile projectile, long maxTicks) {
        projectile.setPersistent(false);
        projectile.getScheduler().runDelayed(plugin, task -> {
            if (!projectile.isDead() && projectile.isValid()) {
                projectile.remove();
            }
        }, null, maxTicks);
    }
}
