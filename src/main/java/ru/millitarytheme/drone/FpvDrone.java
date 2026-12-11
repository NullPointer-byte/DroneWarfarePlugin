package ru.millitarytheme.drone;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Bat;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import ru.millitarytheme.ExplosionUtil;
import ru.millitarytheme.MillitaryTheme;
import ru.millitarytheme.ProtectHook;

public final class FpvDrone implements ManagedDrone {

    private static final double SPEED = 1.35;
    private static final double COLLISION_DISTANCE = 1.5;
    private static final float EXPLOSION_POWER = 5.0F;
    private static final long SOUND_INTERVAL = 8L;
    private static final float SOUND_PITCH = 3.35F;

    private final MillitaryTheme plugin;
    private final DroneManager manager;
    private final Player pilot;
    private final Location returnLocation;

    private Bat bat;
    private ItemDisplay droneDisplay;
    private volatile boolean destroyed;
    private long soundTick;

    public FpvDrone(MillitaryTheme plugin, DroneManager manager, Player pilot) {
        this.plugin = plugin;
        this.manager = manager;
        this.pilot = pilot;
        this.returnLocation = pilot.getLocation().clone();
    }

    public void spawn() {
        Location spawnLocation = pilot.getLocation().clone().add(0, 1.5, 0);

        Bukkit.getRegionScheduler().execute(plugin, spawnLocation, () -> {
            if (destroyed || !pilot.isOnline() || pilot.isDead()) {
                manager.unregister(pilot);
                ru.millitarytheme.EconomyManager.deposit(pilot, 10000.0);
                return;
            }

            World world = spawnLocation.getWorld();
            if (world == null) {
                manager.unregister(pilot);
                ru.millitarytheme.EconomyManager.deposit(pilot, 10000.0);
                return;
            }

            bat = (Bat) world.spawnEntity(spawnLocation, EntityType.BAT);
            bat.setInvulnerable(false);
            bat.setSilent(false);
            bat.setAwake(true);
            bat.setPersistent(false);

            if (bat.getAttribute(Attribute.SCALE) != null) {
                bat.getAttribute(Attribute.SCALE).setBaseValue(2.5);
            }

            bat.addPassenger(pilot);
            spawnDisplay(spawnLocation, world);
            hideBatFromEveryoneExceptPilot();
            startFlight();
        });
    }

    private void spawnDisplay(Location location, World world) {
        droneDisplay = world.spawn(location, ItemDisplay.class, display -> {
            ItemStack modelItem = new ItemStack(Material.PAPER);
            ItemMeta meta = modelItem.getItemMeta();
            if (meta != null) {
                meta.setItemModel(new NamespacedKey("militarytheme", "fpv_drone_model"));
                modelItem.setItemMeta(meta);
            }
            display.setItemStack(modelItem);
            display.setTransformation(new Transformation(
                    new org.joml.Vector3f(0f, 0f, 0f),
                    new org.joml.Quaternionf(),
                    new org.joml.Vector3f(1.0f, 1.0f, 1.0f),
                    new org.joml.Quaternionf()
            ));
            display.setVisibleByDefault(true);
            display.setPersistent(false);
        });
    }

    private void hideBatFromEveryoneExceptPilot() {
        if (bat == null) return;

        for (Player online : Bukkit.getOnlinePlayers()) {
            if (online.equals(pilot)) continue;
            online.getScheduler().run(plugin, task -> {
                if (bat != null && bat.isValid()) {
                    online.hideEntity(plugin, bat);
                }
            }, null);
        }
    }

    private void startFlight() {
        bat.getScheduler().runAtFixedRate(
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
                    if (!bat.isValid()) {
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
        if (!bat.getPassengers().contains(pilot)) {
            destroy(false);
            return;
        }

        Location current = bat.getLocation();
        Location pilotLocation = pilot.getLocation();
        float yaw = pilotLocation.getYaw();
        float pitch = pilotLocation.getPitch();
        Vector direction = getDirection(yaw, pitch);

        if (pilot.isSneaking()) {
            bat.setVelocity(new Vector(0, 0, 0));
            playFlightSound(current);
            spawnIdleParticles(current);
            syncDisplay(current, yaw, pitch);
            return;
        }

        if (hasBlockCollision(current, direction)) {
            explode(current);
            return;
        }

        bat.setRotation(yaw, pitch);
        bat.setVelocity(direction.multiply(SPEED));
        spawnFlightParticles(current, direction);
        playFlightSound(current);
        syncDisplay(current, yaw, pitch);
    }

    private void syncDisplay(Location location, float yaw, float pitch) {
        ItemDisplay dRef = droneDisplay;
        if (dRef == null || !plugin.isEnabled()) return;
        Location target = location.clone();
        target.setYaw(yaw);
        target.setPitch(pitch);
        dRef.getScheduler().execute(plugin, () -> {
            if (dRef.isValid()) {
                dRef.teleportAsync(target);
            }
        }, null, 1L);
    }

    private Vector getDirection(float yaw, float pitch) {
        double yawRadians = Math.toRadians(yaw);
        double pitchRadians = Math.toRadians(pitch);
        double x = -Math.sin(yawRadians) * Math.cos(pitchRadians);
        double y = -Math.sin(pitchRadians);
        double z = Math.cos(yawRadians) * Math.cos(pitchRadians);
        return new Vector(x, y, z).normalize();
    }

    private boolean hasBlockCollision(Location location, Vector direction) {
        World world = location.getWorld();
        if (world == null) return true;
        RayTraceResult result = world.rayTraceBlocks(
                location,
                direction,
                COLLISION_DISTANCE,
                org.bukkit.FluidCollisionMode.NEVER,
                true
        );
        return result != null;
    }

    private void playFlightSound(Location location) {
        if (soundTick++ % SOUND_INTERVAL != 0) return;
        World world = location.getWorld();
        if (world == null) return;
        world.playSound(location, Sound.ENTITY_BEE_LOOP, 0.8F, SOUND_PITCH);
    }

    private void spawnFlightParticles(Location location, Vector direction) {
        World world = location.getWorld();
        if (world == null) return;
        Location trail = location.clone().add(direction.clone().multiply(-0.5));
        world.spawnParticle(Particle.ELECTRIC_SPARK, trail, 2, 0.08, 0.08, 0.08, 0.01);
        world.spawnParticle(Particle.SMOKE, trail, 1, 0.04, 0.04, 0.04, 0.01);
    }

    private void spawnIdleParticles(Location location) {
        World world = location.getWorld();
        if (world == null) return;
        world.spawnParticle(Particle.ELECTRIC_SPARK, location, 1, 0.15, 0.08, 0.15, 0.01);
    }

    public void explode(Location location) {
        if (destroyed) return;
        destroyed = true;

        boolean shouldReturn = pilot.isOnline() && !pilot.isDead();
        manager.unregister(pilot);
        cleanupEntities();
        spawnCrashEffect(location);

        Bukkit.getRegionScheduler().execute(plugin, location, () -> {
            World world = location.getWorld();
            if (world == null) return;
            if (ProtectHook.canExplode(location, pilot)) {
                world.createExplosion(location, EXPLOSION_POWER, false, false, pilot);
            }
            ExplosionUtil.makeCrater(plugin, location, 4, 2, "#FpvDrone", pilot, null);
        });

        if (shouldReturn) {
            returnPilot();
        }
    }

    public void destroy() {
        destroy(true);
    }

    @Override
    public void destroy(boolean returnToOrigin) {
        if (destroyed) return;
        destroyed = true;

        boolean shouldReturn = returnToOrigin && pilot.isOnline() && !pilot.isDead();
        manager.unregister(pilot);
        cleanupEntities();

        if (shouldReturn) {
            returnPilot();
        }
    }

    private void cleanupEntities() {
        Bat bRef = bat;
        if (bRef != null && bRef.isValid()) {
            if (plugin.isEnabled()) {
                bRef.getScheduler().execute(plugin, () -> {
                    if (bRef.isValid()) {
                        bRef.removePassenger(pilot);
                        bRef.remove();
                    }
                }, null, 1L);
            } else {
                bRef.removePassenger(pilot);
                bRef.remove();
            }
        }

        ItemDisplay dRef = droneDisplay;
        if (dRef != null && dRef.isValid()) {
            if (plugin.isEnabled()) {
                dRef.getScheduler().execute(plugin, () -> {
                    if (dRef.isValid()) dRef.remove();
                }, null, 1L);
            } else {
                dRef.remove();
            }
        }
    }

    private void spawnCrashEffect(Location location) {
        World world = location.getWorld();
        if (world == null) return;

        for (int y = 0; y < 10; y++) {
            Location particleLocation = location.clone().add(0, y * 0.45, 0);
            world.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, particleLocation, 7, 0.45, 0.15, 0.45, 0.02);
            world.spawnParticle(Particle.ASH, particleLocation, 10, 0.65, 0.15, 0.65, 0.03);
        }
        world.spawnParticle(Particle.LARGE_SMOKE, location, 25, 0.8, 0.4, 0.8, 0.04);
        world.playSound(location, Sound.ENTITY_GENERIC_EXPLODE, 1.2F, 0.8F);
    }

    private void returnPilot() {
        if (!pilot.isOnline() || pilot.isDead()) return;
        pilot.getScheduler().execute(plugin, () -> {
            if (pilot.isOnline() && !pilot.isDead()) {
                pilot.teleportAsync(returnLocation);
            }
        }, null, 1L);
    }

    public Bat getBat() {
        return bat;
    }

    @Override
    public Entity getMountEntity() {
        return bat;
    }

    @Override
    public Player getPilot() {
        return pilot;
    }

    @Override
    public boolean isDestroyed() {
        return destroyed;
    }
}
