package ru.millitarytheme.command;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import ru.millitarytheme.EconomyManager;
import ru.millitarytheme.MillitaryTheme;
import ru.millitarytheme.drone.DroneManager;
import ru.millitarytheme.drone.ManagedDrone;

public final class DroneCommand implements CommandExecutor {

    private static final double SHAHED_PRICE = 20000.0;
    private static final double FPV_PRICE = 10000.0;
    private static final double PREDATOR_PRICE = 45000.0;

    private final DroneManager droneManager;

    public DroneCommand(DroneManager droneManager, MillitaryTheme plugin) {
        this.droneManager = droneManager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Команду может использовать только игрок.");
            return true;
        }

        if (args.length != 1) {
            sendUsage(player);
            return true;
        }

        if (droneManager.hasDrone(player)) {
            player.sendMessage("У тебя уже есть активный дрон.");
            return true;
        }

        String type = args[0].toLowerCase();
        switch (type) {
            case "shahed" -> launchWithPayment(player, SHAHED_PRICE, "Shahed", () -> droneManager.launch(player));
            case "fpv" -> launchWithPayment(player, FPV_PRICE, "FPV-дрон", () -> droneManager.launchFpv(player));
            case "predator" -> launchWithPayment(player, PREDATOR_PRICE, "MQ-1 Predator", () -> droneManager.launchPredator(player));
            default -> sendUsage(player);
        }
        return true;
    }

    private void launchWithPayment(Player player, double price, String label, java.util.function.Supplier<ManagedDrone> launcher) {
        if (!EconomyManager.canAfford(player, price)) {
            player.sendMessage("Недостаточно средств (" + (long) price + ") для запуска " + label + ".");
            return;
        }
        if (!EconomyManager.withdraw(player, price)) {
            player.sendMessage("Не удалось списать средства.");
            return;
        }
        ManagedDrone drone = launcher.get();
        if (drone == null) {
            EconomyManager.deposit(player, price);
            player.sendMessage("Не удалось запустить " + label + ". Средства возвращены.");
            return;
        }
        player.sendMessage(label + " запущен.");
    }

    private void sendUsage(Player player) {
        player.sendMessage("Использование:");
        player.sendMessage("/drone shahed");
        player.sendMessage("/drone fpv");
        player.sendMessage("/drone predator");
    }
}
