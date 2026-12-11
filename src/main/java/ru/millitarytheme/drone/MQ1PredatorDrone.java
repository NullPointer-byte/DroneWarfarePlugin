package ru.millitarytheme.drone;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Phantom;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import ru.millitarytheme.MillitaryTheme;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public final class MQ1PredatorDrone implements ManagedDrone {

    private static final double SPEED = 1.0;
    private static final float SOUND_PITCH = 0.75F;
    private static final int MAX_BOMBS = 8;
    private static final long SOUND_INTERVAL = 20L;

    private int soundTick = 0;

    private final MillitaryTheme plugin;
    private final DroneManager manager;
    private final Player pilot;
    private final Location spawnLocation;
    private final List<PredatorBomb> activeBombs = new CopyOnWriteArrayList<>();

    private Phantom phantom;
    private int bombsRemaining = MAX_BOMBS;
    private volatile boolean destroyed;

    public MQ1PredatorDrone(Player pilot, Location spawnLocation, MillitaryTheme plugin) {
        this(pilot, spawnLocation, plugin, plugin.getDroneManager());
    }

    public MQ1PredatorDrone(Player pilot, Location spawnLocation, MillitaryTheme plugin, DroneManager manager) {
        this.plugin = plugin;
        this.manager = manager;
        this.pilot = pilot;
        this.spawnLocation = spawnLocation.clone();
    }

    public void spawn() {
        Bukkit.getRegionScheduler().execute(plugin, spawnLocation, () -> {
            if (destroyed || !pilot.isOnline() || pilot.isDead()) {
                ru.millitarytheme.EconomyManager.deposit(pilot, 45000.0);
                if (manager != null) manager.unregister(pilot);
                return;
            }

            World world = spawnLocation.getWorld();
            if (world == null) {
                ru.millitarytheme.EconomyManager.deposit(pilot, 45000.0);
                if (manager != null) manager.unregister(pilot);
                return;
            }

            phantom = (Phantom) world.spawnEntity(spawnLocation, EntityType.PHANTOM);
            setupPhantom();
            phantom.addPassenger(pilot);
            updateBombsDisplay();
            startFlight();
        });
    }

    private void setupPhantom() {
        phantom.setSize(15);
        phantom.setShouldBurnInDay(false);
        phantom.setGravity(false);
        phantom.setInvulnerable(false);
        phantom.setSilent(false);
        phantom.setPersistent(false);
    }

    private void startFlight() {
        phantom.getScheduler().runAtFixedRate(
                plugin,
                task -> {
                    if (destroyed) {
                        task.cancel();
                        return;
                    }
                    if (!pilot.isOnline() || pilot.isDead()) {
                        task.cancel();
                        destroy(false);
                        return;
                    }
                    if (!phantom.isValid()) {
                        task.cancel();
                        destroy(false);
                        return;
                    }
                    updateFlight();
                },
                () -> destroy(false),
                1L,
                1L
        );
    }

    private void updateFlight() {
        if (!phantom.getPassengers().contains(pilot)) {
            destroy(false);
            return;
        }

        Location pilotLocation = pilot.getLocation();
        float yaw = pilotLocation.getYaw();
        float pitch = pilotLocation.getPitch();
        Vector direction = getDirection(yaw, pitch);

        phantom.setRotation(yaw, pitch);
        phantom.setVelocity(direction.multiply(SPEED));

        soundTick++;
        if (soundTick >= SOUND_INTERVAL) {
            soundTick = 0;
            World world = phantom.getWorld();
            world.playSound(phantom, Sound.ENTITY_BEE_LOOP, 0.8F, SOUND_PITCH);
        }
    }

    private Vector getDirection(float yaw, float pitch) {
        double yawRadians = Math.toRadians(yaw);
        double pitchRadians = Math.toRadians(pitch);
        double x = -Math.sin(yawRadians) * Math.cos(pitchRadians);
        double y = -Math.sin(pitchRadians);
        double z = Math.cos(yawRadians) * Math.cos(pitchRadians);
        return new Vector(x, y, z).normalize();
    }

    public void dropBomb() {
        if (destroyed || bombsRemaining <= 0) return;
        if (phantom == null || !phantom.isValid()) return;

        Location bombLocation = phantom.getLocation().clone().add(0, -2.0, 0);
        PredatorBomb bomb = new PredatorBomb(plugin, bombLocation, pilot);
        activeBombs.add(bomb);
        activeBombs.removeIf(PredatorBomb::hasExploded);
        bombsRemaining--;
        updateBombsDisplay();
    }

    private void updateBombsDisplay() {
        if (!pilot.isOnline()) return;
        pilot.sendActionBar(Component.text("Бомбы: ", NamedTextColor.GRAY)
                .append(Component.text(bombsRemaining, NamedTextColor.WHITE))
                .append(Component.text("/", NamedTextColor.GRAY))
                .append(Component.text(MAX_BOMBS, NamedTextColor.WHITE)));
    }

    public int getBombsRemaining() {
        return bombsRemaining;
    }

    public Phantom getPhantom() {
        return phantom;
    }

    @Override
    public Entity getMountEntity() {
        return phantom;
    }

    @Override
    public Player getPilot() {
        return pilot;
    }

    @Override
    public boolean isDestroyed() {
        return destroyed;
    }

    public void destroy() {
        destroy(false);
    }

    @Override
    public void destroy(boolean returnPilot) {
        if (destroyed) return;
        destroyed = true;

        if (manager != null) {
            manager.unregister(pilot);
        }

        for (PredatorBomb bomb : activeBombs) {
            if (!bomb.hasExploded()) {
                bomb.remove();
            }
        }
        activeBombs.clear();

        Phantom pRef = phantom;
        if (pRef != null && pRef.isValid()) {
            if (plugin.isEnabled()) {
                pRef.getScheduler().execute(plugin, () -> {
                    if (pRef.isValid()) {
                        pRef.removePassenger(pilot);
                        pRef.remove();
                    }
                }, null, 1L);
            } else {
                pRef.removePassenger(pilot);
                pRef.remove();
            }
        }

        if (pilot.isOnline()) {
            pilot.sendActionBar(Component.empty());
        }
    }

    public void handleLeftClick() {
        dropBomb();
    }
}
