package ru.millitarytheme;

import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;

public class EconomyManager {
    private static Economy econ = null;

    public static boolean setupEconomy() {
        if (Bukkit.getPluginManager().getPlugin("Vault") == null) {
            econ = null;
            return false;
        }
        RegisteredServiceProvider<Economy> rsp = Bukkit.getServicesManager().getRegistration(Economy.class);
        if (rsp == null) {
            econ = null;
            return false;
        }
        econ = rsp.getProvider();
        return econ != null;
    }

    public static boolean isReady() {
        return econ != null;
    }

    public static boolean canAfford(Player p, double amount) {
        if (econ == null || p == null || amount < 0 || Double.isNaN(amount) || Double.isInfinite(amount)) {
            return false;
        }
        return econ.has(p, amount);
    }

    public static boolean withdraw(Player p, double amount) {
        if (econ == null || p == null || amount < 0 || Double.isNaN(amount) || Double.isInfinite(amount)) {
            return false;
        }
        if (!econ.has(p, amount)) {
            return false;
        }
        EconomyResponse resp = econ.withdrawPlayer(p, amount);
        return resp != null && resp.transactionSuccess();
    }

    public static boolean deposit(Player p, double amount) {
        if (econ == null || p == null || amount <= 0 || Double.isNaN(amount) || Double.isInfinite(amount)) {
            return false;
        }
        EconomyResponse resp = econ.depositPlayer(p, amount);
        return resp != null && resp.transactionSuccess();
    }

    public static double getBalance(Player p) {
        return (econ == null || p == null) ? 0.0 : econ.getBalance(p);
    }
}
