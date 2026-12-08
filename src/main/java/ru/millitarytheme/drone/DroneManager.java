package ru.millitarytheme.drone;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import ru.millitarytheme.MillitaryTheme;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class DroneManager {

    private final MillitaryTheme plugin;
    private final Map<UUID, ManagedDrone> drones = new ConcurrentHashMap<>();

    public DroneManager(MillitaryTheme plugin) {
        this.plugin = plugin;
    }

    public Drone launch(Player player) {
        Drone drone = new Drone(plugin, this, player);
        if (drones.putIfAbsent(player.getUniqueId(), drone) != null) {
            return null;
        }
        drone.spawn();
        return drone;
    }

    public FpvDrone launchFpv(Player player) {
        FpvDrone drone = new FpvDrone(plugin, this, player);
        if (drones.putIfAbsent(player.getUniqueId(), drone) != null) {
            return null;
        }
        drone.spawn();
        return drone;
    }

    public MQ1PredatorDrone launchPredator(Player player) {
        Location location = player.getLocation().clone().add(0, 5, 0);
        MQ1PredatorDrone predator = new MQ1PredatorDrone(player, location, plugin, this);
        if (drones.putIfAbsent(player.getUniqueId(), predator) != null) {
            return null;
        }
        predator.spawn();
        return predator;
    }

    public void destroy(Player player, boolean returnPilot) {
        destroy(player.getUniqueId(), returnPilot);
    }

    public void destroy(UUID playerId, boolean returnPilot) {
        ManagedDrone drone = drones.remove(playerId);
        if (drone != null) {
            drone.destroy(returnPilot);
        }
    }

    public void remove(Player player) {
        destroy(player.getUniqueId(), true);
    }

    public void remove(UUID playerId) {
        destroy(playerId, true);
    }

    public void unregister(Player player) {
        drones.remove(player.getUniqueId());
    }

    public void unregister(UUID playerId) {
        drones.remove(playerId);
    }

    public ManagedDrone getDrone(Player player) {
        return drones.get(player.getUniqueId());
    }

    public MQ1PredatorDrone getPredator(Player player) {
        ManagedDrone drone = drones.get(player.getUniqueId());
        return (drone instanceof MQ1PredatorDrone predator) ? predator : null;
    }

    public boolean hasDrone(Player player) {
        return drones.containsKey(player.getUniqueId());
    }

    public Collection<ManagedDrone> getDrones() {
        return drones.values();
    }

    public void shutdown() {
        for (ManagedDrone drone : List.copyOf(drones.values())) {
            drone.destroy(false);
        }
        drones.clear();
    }
}
