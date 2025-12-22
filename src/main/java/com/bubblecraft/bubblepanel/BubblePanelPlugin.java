package com.bubblecraft.bubblepanel;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public class BubblePanelPlugin extends JavaPlugin {
    private DailyRewardsPanel dailyPanel;
    private DailyRewardsDataStore dataStore;
    private DailyRewardsService dailyService;
    private Integer autosaveTaskId;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        this.dataStore = new DailyRewardsDataStore(this);
        this.dataStore.load();
        this.dailyService = new DailyRewardsService(this, dataStore);

        // Register panel
        this.dailyPanel = new DailyRewardsPanel(this);
        if (getConfig().getBoolean("daily.enabled", true)) {
            Bukkit.getPluginManager().registerEvents(dailyPanel, this);
        }

        startAutosave();

        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            try {
                boolean ok1 = new BubbleDailyRewardsPlaceholders(this, "bubbledailyrewards").register();
                boolean ok2 = new BubbleDailyRewardsPlaceholders(this, "bdr").register();
                if (ok1 || ok2) {
                    getLogger().info("PlaceholderAPI placeholders registered: %bubbledailyrewards_*% and/or %bdr_*%.");
                } else {
                    getLogger().warning("PlaceholderAPI expansion registration returned false.");
                }
            } catch (Throwable t) {
                getLogger().warning("Failed to register PlaceholderAPI expansion: " + t.getMessage());
            }
        }

        getLogger().info("BubbleDailyRewards enabled");
    }

    @Override
    public void onDisable() {
        if (autosaveTaskId != null) {
            Bukkit.getScheduler().cancelTask(autosaveTaskId);
            autosaveTaskId = null;
        }
        if (dataStore != null) {
            dataStore.saveNow();
        }
        getLogger().info("BubbleDailyRewards disabled");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("bdr")) {
            if (!sender.hasPermission("bubbledailyrewards.admin")) {
                sender.sendMessage(MiniMsg.parse(message("messages.no-permission", "<red>You don't have permission.")));
                return true;
            }
            if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
                reloadConfig();
                if (dataStore != null) dataStore.load();
                startAutosave();
                if (dailyPanel != null) dailyPanel.refreshAllOpen();
                sender.sendMessage(MiniMsg.parse(message("messages.reload-success", "<green>BubbleDailyRewards reloaded.")));
                return true;
            }
            sender.sendMessage(MiniMsg.parse("<yellow>Usage: /bdr reload"));
            return true;
        }

        if (command.getName().equalsIgnoreCase("daily")) {
            if (!getConfig().getBoolean("daily.enabled", true)) {
                sender.sendMessage(MiniMsg.parse(message("messages.disabled", "<red>Daily rewards are currently disabled.")));
                return true;
            }
            if (!(sender instanceof Player p)) {
                sender.sendMessage(MiniMsg.parse(message("messages.only-player", "<red>This command can only be run by a player.")));
                return true;
            }
            // Don't rely on plugin.yml command permission so we can support flexible permission setups.
            String dailyPerm = getConfig().getString("daily.command.permission", "bubblepanel.daily");
            boolean hasPerm = p.hasPermission(dailyPerm) || p.hasPermission("bubbledailyrewards.daily");
            if (!hasPerm) {
                p.sendMessage(MiniMsg.parse(message("messages.no-permission", "<red>You don't have permission.")));
                return true;
            }
            dailyPanel.open(p);
            return true;
        }
        return false;
    }

    private String message(String path, String fallback) {
        String prefix = getConfig().getString("messages.prefix", "");
        String raw = getConfig().getString(path, fallback);
        if (raw == null) raw = fallback;
        return raw.replace("{prefix}", prefix);
    }

    public DailyRewardsPanel getDailyPanel() {
        return dailyPanel;
    }

    public DailyRewardsDataStore getDataStore() {
        return dataStore;
    }

    public DailyRewardsService getDailyService() {
        return dailyService;
    }

    private void startAutosave() {
        if (autosaveTaskId != null) {
            Bukkit.getScheduler().cancelTask(autosaveTaskId);
            autosaveTaskId = null;
        }
        if (dataStore == null) return;

        if (!getConfig().getBoolean("storage.autosave.enabled", true)) return;
        long intervalSeconds = Math.max(10L, getConfig().getLong("storage.autosave.interval-seconds", 120L));

        autosaveTaskId = Bukkit.getScheduler().runTaskTimer(this, () -> {
            try {
                dataStore.saveIfDirty();
            } catch (Throwable t) {
                getLogger().warning("Autosave failed: " + t.getMessage());
            }
        }, intervalSeconds * 20L, intervalSeconds * 20L).getTaskId();
    }
}
