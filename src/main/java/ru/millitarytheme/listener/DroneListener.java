package ru.millitarytheme.listener;

import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import ru.millitarytheme.drone.DroneManager;
import ru.millitarytheme.drone.ManagedDrone;

import java.util.List;

public final class DroneListener implements Listener {

    private final DroneManager droneManager;

    public DroneListener(DroneManager droneManager) {
        this.droneManager = droneManager;
    }

    @EventHandler
    public void onEntityDeath(EntityDeathEvent event) {
        Entity entity = event.getEntity();
        for (ManagedDrone drone : List.copyOf(droneManager.getDrones())) {
            if (drone.getMountEntity() != entity) continue;
            droneManager.destroy(drone.getPilot(), false);
            event.getDrops().clear();
            event.setDroppedExp(0);
            return;
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerDeath(PlayerDeathEvent event) {
        droneManager.destroy(event.getEntity(), false);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(PlayerQuitEvent event) {
        droneManager.destroy(event.getPlayer(), false);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerTeleport(PlayerTeleportEvent event) {
        Player player = event.getPlayer();
        if (droneManager.hasDrone(player)) {
            droneManager.destroy(player, false);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDismount(EntityDismountEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        ManagedDrone drone = droneManager.getDrone(player);
        if (drone != null && drone.getMountEntity() == event.getDismounted()) {
            droneManager.destroy(player, false);
        }
    }
}
