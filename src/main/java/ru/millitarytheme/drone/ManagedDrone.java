package ru.millitarytheme.drone;

import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

public interface ManagedDrone {

    Player getPilot();

    Entity getMountEntity();

    void destroy(boolean returnPilot);

    boolean isDestroyed();
}
