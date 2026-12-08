package ru.millitarytheme;

import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import ru.florestdev.florestRollback.FlorestRollback;
import ru.millitarytheme.command.DroneCommand;
import ru.millitarytheme.command.GunCommand;
import ru.millitarytheme.drone.DroneManager;
import ru.millitarytheme.guns.AK;
import ru.millitarytheme.guns.Flamethrower;
import ru.millitarytheme.guns.Pistol;
import ru.millitarytheme.guns.RPG;
import ru.millitarytheme.guns.Shotgun;
import ru.millitarytheme.guns.Sniper;
import ru.millitarytheme.listener.DroneListener;
import ru.millitarytheme.listener.GunGuardListener;
import ru.millitarytheme.listener.PredatorListener;

public final class MillitaryTheme extends JavaPlugin {

    private DroneManager droneManager;
    private FlorestRollback rollback;

    public FlorestRollback getRollback() {
        return rollback;
    }

    @Override
    public void onEnable() {
        Plugin rollbackPlugin = getServer().getPluginManager().getPlugin("FlorestRollback");
        if (!(rollbackPlugin instanceof FlorestRollback fr) || !rollbackPlugin.isEnabled()) {
            getLogger().severe("FlorestRollback не найден или выключен! Плагин отключается.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        this.rollback = fr;

        if (!EconomyManager.setupEconomy()) {
            getLogger().severe("Экономика Vault не найдена! Плагин отключается.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        droneManager = new DroneManager(this);

        if (getCommand("drone") != null) {
            getCommand("drone").setExecutor(new DroneCommand(droneManager, this));
        }

        if (getCommand("gun") != null) {
            getCommand("gun").setExecutor(new GunCommand(this));
        }

        getServer().getPluginManager().registerEvents(new DroneListener(droneManager), this);
        getServer().getPluginManager().registerEvents(new PredatorListener(droneManager), this);
        getServer().getPluginManager().registerEvents(new GunGuardListener(this), this);
        getServer().getPluginManager().registerEvents(new InstallRPOnConnect(), this);

        getServer().getPluginManager().registerEvents(new RPG(this), this);
        getServer().getPluginManager().registerEvents(new Pistol(this), this);
        getServer().getPluginManager().registerEvents(new AK(this), this);
        getServer().getPluginManager().registerEvents(new Shotgun(this), this);
        getServer().getPluginManager().registerEvents(new Sniper(this), this);
        getServer().getPluginManager().registerEvents(new Flamethrower(this), this);

        getLogger().info("MillitaryTheme включён.");
    }

    @Override
    public void onDisable() {
        if (droneManager != null) {
            droneManager.shutdown();
        }
        getLogger().info("MillitaryTheme выключен.");
    }

    public DroneManager getDroneManager() {
        return droneManager;
    }
}
