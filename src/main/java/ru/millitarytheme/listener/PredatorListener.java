package ru.millitarytheme.listener;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import ru.millitarytheme.drone.DroneManager;
import ru.millitarytheme.drone.MQ1PredatorDrone;

public final class PredatorListener implements Listener {

    private final DroneManager droneManager;

    public PredatorListener(DroneManager droneManager) {
        this.droneManager = droneManager;
    }

    @EventHandler
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.LEFT_CLICK_AIR
                && event.getAction() != Action.LEFT_CLICK_BLOCK) {
            return;
        }
        MQ1PredatorDrone predator = droneManager.getPredator(event.getPlayer());
        if (predator != null) {
            predator.handleLeftClick();
        }
    }
}
