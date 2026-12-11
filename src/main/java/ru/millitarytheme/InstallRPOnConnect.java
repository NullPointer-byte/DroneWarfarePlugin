package ru.millitarytheme;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.geysermc.geyser.api.GeyserApi;

import java.util.UUID;

public class InstallRPOnConnect implements Listener {

    private static final String PACK_URL = "https://raw.githubusercontent.com/florestdev/DroneWarfarePlugin/florest_code/datapack/MilitaryThemeGuns.zip";

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (Bukkit.getPluginManager().isPluginEnabled("Geyser-Spigot")
                && GeyserBridge.isBedrock(player.getUniqueId())) {
            return;
        }
        player.setResourcePack(PACK_URL);
    }

    private static final class GeyserBridge {
        private static boolean isBedrock(UUID uuid) {
            try {
                GeyserApi api = GeyserApi.api();
                return api != null && api.isBedrockPlayer(uuid);
            } catch (Throwable ignored) {
                return false;
            }
        }
    }
}
