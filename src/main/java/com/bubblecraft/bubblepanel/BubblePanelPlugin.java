package com.bubblecraft.bubblepanel;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public class BubblePanelPlugin extends JavaPlugin {
    private DailyRewardsPanel dailyPanel;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        // Register panel
        this.dailyPanel = new DailyRewardsPanel(this);
        Bukkit.getPluginManager().registerEvents(dailyPanel, this);
        getLogger().info("BubblePanel enabled");
    }

    @Override
    public void onDisable() {
        getLogger().info("BubblePanel disabled");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("daily")) {
            if (!(sender instanceof Player p)) {
                sender.sendMessage("This command can only be run by a player.");
                return true;
            }
            if (!p.hasPermission("bubblepanel.daily")) {
                p.sendMessage("You don't have permission.");
                return true;
            }
            dailyPanel.open(p);
            return true;
        }
        return false;
    }

    public DailyRewardsPanel getDailyPanel() {
        return dailyPanel;
    }
}
