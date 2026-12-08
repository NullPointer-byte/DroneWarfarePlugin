package ru.millitarytheme.guns;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import ru.millitarytheme.ExplosionUtil;
import ru.millitarytheme.MillitaryTheme;
import ru.millitarytheme.ProtectHook;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class RPG implements Listener {

    private static final int RADIUS = 10;
    private static final long SHOT_COOLDOWN_MS = 250L;
    private static final String RPG_TAG = "#RPG";

    private final NamespacedKey rpgKey;
    private final NamespacedKey modelKey;
    private final MillitaryTheme plugin;
    private final Map<UUID, Long> lastShotMs = new ConcurrentHashMap<>();

    public RPG(MillitaryTheme plugin) {
        this.plugin = plugin;
        this.rpgKey = new NamespacedKey(plugin, "rpg_weapon");
        this.modelKey = new NamespacedKey("militarytheme", "rpg_model");
    }

    public void giveRPG(Player player) {
        ItemStack crossbow = new ItemStack(Material.CROSSBOW);
        ItemMeta meta = crossbow.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§cRPG");
            meta.setItemModel(modelKey);
            meta.getPersistentDataContainer().set(rpgKey, PersistentDataType.BYTE, (byte) 1);
            crossbow.setItemMeta(meta);
        }
        player.getInventory().addItem(crossbow);
    }

    @EventHandler
    public void onShoot(EntityShootBowEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        ItemStack bow = event.getBow();
        if (bow == null || bow.getType() != Material.CROSSBOW) return;
        ItemMeta meta = bow.getItemMeta();
        if (meta == null) return;
        if (!meta.getPersistentDataContainer().has(rpgKey, PersistentDataType.BYTE)) return;

        if (bow.containsEnchantment(Enchantment.MULTISHOT) || !bow.getEnchantments().isEmpty()) {
            for (Enchantment ench : bow.getEnchantments().keySet()) {
                bow.removeEnchantment(ench);
            }
            event.setCancelled(true);
            player.sendMessage("§cЗачарования на RPG запрещены.");
            return;
        }

        long now = System.currentTimeMillis();
        Long prev = lastShotMs.get(player.getUniqueId());
        if (prev != null && (now - prev) < SHOT_COOLDOWN_MS) {
            event.setCancelled(true);
            return;
        }
        lastShotMs.put(player.getUniqueId(), now);

        Entity projectile = event.getProjectile();
        if (projectile instanceof Projectile proj) {
            proj.getPersistentDataContainer().set(rpgKey, PersistentDataType.BYTE, (byte) 1);
            GunUtil.scheduleBulletCleanup(plugin, proj, 100L);
        }
    }

    @EventHandler
    public void onHit(ProjectileHitEvent event) {
        Projectile projectile = event.getEntity();
        if (!projectile.getPersistentDataContainer().has(rpgKey, PersistentDataType.BYTE)) return;

        Location hitLoc = projectile.getLocation();
        if (hitLoc.getWorld() == null) return;

        Player shooter = (projectile.getShooter() instanceof Player p) ? p : null;
        if (ProtectHook.canExplode(hitLoc, shooter)) {
            hitLoc.getWorld().createExplosion(hitLoc, 4.0f, false, false, shooter);
        }
        ExplosionUtil.makeCrater(plugin, hitLoc, RADIUS, 0, RPG_TAG, shooter, null);

        projectile.remove();
    }

    @EventHandler
    public void onQuit(org.bukkit.event.player.PlayerQuitEvent event) {
        lastShotMs.remove(event.getPlayer().getUniqueId());
    }
}
