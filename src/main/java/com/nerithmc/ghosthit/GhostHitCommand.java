package com.nerithmc.ghosthit;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.List;
import java.util.Locale;

public final class GhostHitCommand implements CommandExecutor, TabCompleter {

    private final NerithMcGhostHitSystem plugin;
    private final GhostHitMonitor monitor;

    public GhostHitCommand(NerithMcGhostHitSystem plugin, GhostHitMonitor monitor) {
        this.plugin = plugin;
        this.monitor = monitor;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sendUsage(sender);
            return true;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "on" -> {
                plugin.setSystemEnabled(true);
                sender.sendMessage(NerithMcGhostHitSystem.PREFIX + "§aGhostHit enabled.");
            }
            case "off" -> {
                plugin.setSystemEnabled(false);
                sender.sendMessage(NerithMcGhostHitSystem.PREFIX + "§cGhostHit disabled.");
            }
            case "damage" -> handleDamage(sender, args);
            case "status" -> sender.sendMessage(NerithMcGhostHitSystem.PREFIX
                    + "§7Enabled: " + (plugin.isSystemEnabled() ? "§ayes" : "§cno")
                    + " §7| Damage: §e" + format(plugin.getDamage()) + " HP"
                    + " §7| Reach: §e" + format(plugin.getMeleeReach())
                    + " §7| Ghost hits processed: §e" + monitor.getTotalGhostHits());
            default -> sendUsage(sender);
        }
        return true;
    }

    private void handleDamage(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(NerithMcGhostHitSystem.PREFIX
                    + "§7Current damage: §e" + format(plugin.getDamage()) + " HP §7(heart = 2)");
            return;
        }

        double value;
        try {
            value = Double.parseDouble(args[1]);
        } catch (NumberFormatException e) {
            sender.sendMessage(NerithMcGhostHitSystem.PREFIX + "§cPlease enter a valid number.");
            return;
        }

        if (!Double.isFinite(value) || value < 0 || value > 1000) {
            sender.sendMessage(NerithMcGhostHitSystem.PREFIX + "§cValue must be between 0 and 1000.");
            return;
        }

        plugin.setDamage(value);
        sender.sendMessage(NerithMcGhostHitSystem.PREFIX
                + "§aDamage set to §e" + format(value) + " HP");
    }

    private void sendUsage(CommandSender sender) {
        sender.sendMessage(NerithMcGhostHitSystem.PREFIX + "§7Commands:");
        sender.sendMessage("§e/ghosthit on §7- Enable the system");
        sender.sendMessage("§e/ghosthit off §7- Disable the system");
        sender.sendMessage("§e/ghosthit damage <amount> §7- Set damage per hit (2 = one heart)");
        sender.sendMessage("§e/ghosthit status §7- Show current status");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return filter(List.of("on", "off", "damage", "status"), args[0]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("damage")) {
            return List.of("1", "2", "4", "6", "10");
        }
        return List.of();
    }

    private List<String> filter(List<String> options, String input) {
        String lower = input.toLowerCase(Locale.ROOT);
        return options.stream().filter(option -> option.startsWith(lower)).toList();
    }

    private static String format(double value) {
        return String.format(Locale.US, "%.1f", value);
    }
}
