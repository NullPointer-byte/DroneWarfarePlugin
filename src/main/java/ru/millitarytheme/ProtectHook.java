package ru.millitarytheme;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.lang.reflect.Method;

public final class ProtectHook {

    private static final boolean WORLD_GUARD_ENABLED;
    private static Object regionContainer;
    private static Method createQueryMethod;
    private static Method adaptLocMethod;
    private static Method adaptPlayerMethod;
    private static Method testStateMethod;
    private static Object worldGuardPlugin;
    private static Object tntFlag;
    private static Object otherExplosionFlag;
    private static Object buildFlag;

    static {
        boolean ready = false;
        if (Bukkit.getPluginManager().isPluginEnabled("WorldGuard")) {
            try {
                Class<?> wgClass = Class.forName("com.sk89q.worldguard.WorldGuard");
                Object wg = wgClass.getMethod("getInstance").invoke(null);
                Object platform = wgClass.getMethod("getPlatform").invoke(wg);
                regionContainer = platform.getClass().getMethod("getRegionContainer").invoke(platform);
                createQueryMethod = regionContainer.getClass().getMethod("createQuery");

                Class<?> bukkitAdapter = Class.forName("com.sk89q.worldedit.bukkit.BukkitAdapter");
                adaptLocMethod = bukkitAdapter.getMethod("adapt", Location.class);
                adaptPlayerMethod = bukkitAdapter.getMethod("adapt", Player.class);

                Class<?> wgBukkit = Class.forName("com.sk89q.worldguard.bukkit.WorldGuardPlugin");
                worldGuardPlugin = wgBukkit.getMethod("inst").invoke(null);

                Class<?> flagsClass = Class.forName("com.sk89q.worldguard.protection.flags.Flags");
                tntFlag = flagsClass.getField("TNT").get(null);
                otherExplosionFlag = flagsClass.getField("OTHER_EXPLOSION").get(null);
                buildFlag = flagsClass.getField("BUILD").get(null);

                Class<?> locClass = Class.forName("com.sk89q.worldedit.util.Location");
                Class<?> assocClass = Class.forName("com.sk89q.worldguard.protection.association.RegionAssociable");
                Class<?> stateFlagClass = Class.forName("com.sk89q.worldguard.protection.flags.StateFlag");
                Class<?> stateFlagArray = java.lang.reflect.Array.newInstance(stateFlagClass, 0).getClass();
                Class<?> queryClass = Class.forName("com.sk89q.worldguard.protection.regions.RegionQuery");
                testStateMethod = queryClass.getMethod("testState", locClass, assocClass, stateFlagArray);
                ready = true;
            } catch (Throwable ignored) {
                ready = false;
            }
        }
        WORLD_GUARD_ENABLED = ready;
    }

    private ProtectHook() {
    }

    public static boolean canExplode(Location location, Player source) {
        if (!WORLD_GUARD_ENABLED || location == null || location.getWorld() == null) {
            return true;
        }
        try {
            Object query = createQueryMethod.invoke(regionContainer);
            Object adaptedLoc = adaptLocMethod.invoke(null, location);
            Object associable = resolveAssociable(source);

            Class<?> stateFlagClass = Class.forName("com.sk89q.worldguard.protection.flags.StateFlag");
            Object flags = java.lang.reflect.Array.newInstance(stateFlagClass, 2);
            java.lang.reflect.Array.set(flags, 0, otherExplosionFlag);
            java.lang.reflect.Array.set(flags, 1, tntFlag);

            boolean explosionAllowed = (boolean) testStateMethod.invoke(query, adaptedLoc, associable, flags);
            if (!explosionAllowed) {
                return false;
            }
            if (source != null) {
                Object buildFlags = java.lang.reflect.Array.newInstance(stateFlagClass, 1);
                java.lang.reflect.Array.set(buildFlags, 0, buildFlag);
                return (boolean) testStateMethod.invoke(query, adaptedLoc, associable, buildFlags);
            }
            return true;
        } catch (Throwable ignored) {
            return true;
        }
    }

    public static boolean canBuild(Location location, Player player) {
        if (!WORLD_GUARD_ENABLED || location == null || location.getWorld() == null) {
            return true;
        }
        try {
            Object query = createQueryMethod.invoke(regionContainer);
            Object adaptedLoc = adaptLocMethod.invoke(null, location);
            Object associable = resolveAssociable(player);
            Class<?> stateFlagClass = Class.forName("com.sk89q.worldguard.protection.flags.StateFlag");
            Object flags = java.lang.reflect.Array.newInstance(stateFlagClass, 1);
            java.lang.reflect.Array.set(flags, 0, buildFlag);
            return (boolean) testStateMethod.invoke(query, adaptedLoc, associable, flags);
        } catch (Throwable ignored) {
            return true;
        }
    }

    private static Object resolveAssociable(Player player) throws ReflectiveOperationException {
        if (player == null) {
            return null;
        }
        Method wrapPlayer = worldGuardPlugin.getClass().getMethod("wrapPlayer", Player.class);
        return wrapPlayer.invoke(worldGuardPlugin, player);
    }
}
