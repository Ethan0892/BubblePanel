package com.bubblecraft.bubblepanel;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class DailyRewardsDataStore {
    private final BubblePanelPlugin plugin;

    private final Object lock = new Object();
    private final Map<UUID, String> lastClaimedByPlayer = new HashMap<>();

    private boolean dirty = false;
    private long lastSaveMillis = 0L;

    public DailyRewardsDataStore(BubblePanelPlugin plugin) {
        this.plugin = plugin;
    }

    public void load() {
        synchronized (lock) {
            lastClaimedByPlayer.clear();
            dirty = false;
        }

        File file = dataFile();
        if (!file.exists()) {
            if (plugin.getConfig().getBoolean("storage.migrate-players-from-config", true)) {
                migrateFromMainConfig();
                saveNow();
            }
            return;
        }

        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection players = yaml.getConfigurationSection("players");
        if (players != null) {
            for (String uuidStr : players.getKeys(false)) {
                try {
                    UUID uuid = UUID.fromString(uuidStr);
                    String last = yaml.getString("players." + uuidStr + ".last_reward_claimed", "");
                    if (last != null && !last.isBlank()) {
                        synchronized (lock) {
                            lastClaimedByPlayer.put(uuid, last);
                        }
                    }
                } catch (IllegalArgumentException ignored) {
                }
            }
        }

        if (plugin.getConfig().getBoolean("storage.migrate-players-from-config", true)) {
            migrateFromMainConfig();
            saveIfDirty();
        }
    }

    public String getLastClaimed(UUID uuid) {
        synchronized (lock) {
            return lastClaimedByPlayer.getOrDefault(uuid, "");
        }
    }

    public void setLastClaimed(UUID uuid, String dateString) {
        synchronized (lock) {
            lastClaimedByPlayer.put(uuid, dateString);
            dirty = true;
        }

        if (plugin.getConfig().getBoolean("storage.save-on-claim", true)) {
            saveIfDirty();
        }
    }

    public void saveIfDirty() {
        boolean shouldSave;
        long debounceMs = Math.max(0L, plugin.getConfig().getLong("storage.save-debounce-ms", 250L));
        synchronized (lock) {
            if (!dirty) return;
            long now = System.currentTimeMillis();
            shouldSave = (now - lastSaveMillis) >= debounceMs;
        }
        if (shouldSave) {
            saveNow();
        }
    }

    public void saveNow() {
        Map<UUID, String> snapshot;
        synchronized (lock) {
            snapshot = new HashMap<>(lastClaimedByPlayer);
        }

        File file = dataFile();
        if (!file.getParentFile().exists() && !file.getParentFile().mkdirs()) {
            plugin.getLogger().warning("Failed to create plugin data folder for " + file.getAbsolutePath());
            return;
        }

        YamlConfiguration yaml = new YamlConfiguration();
        for (Map.Entry<UUID, String> entry : snapshot.entrySet()) {
            yaml.set("players." + entry.getKey() + ".last_reward_claimed", entry.getValue());
        }

        try {
            yaml.save(file);
            synchronized (lock) {
                dirty = false;
                lastSaveMillis = System.currentTimeMillis();
            }
        } catch (IOException e) {
            plugin.getLogger().warning("Failed to save data file: " + e.getMessage());
        }
    }

    public File dataFile() {
        String name = plugin.getConfig().getString("storage.data-file", "data.yml");
        if (name == null || name.isBlank()) name = "data.yml";
        return new File(plugin.getDataFolder(), name);
    }

    private void migrateFromMainConfig() {
        ConfigurationSection players = plugin.getConfig().getConfigurationSection("players");
        if (players == null) return;

        boolean migratedAny = false;
        for (String uuidStr : players.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(uuidStr);
                String last = plugin.getConfig().getString("players." + uuidStr + ".last_reward_claimed", "");
                if (last != null && !last.isBlank()) {
                    synchronized (lock) {
                        if (!lastClaimedByPlayer.containsKey(uuid)) {
                            lastClaimedByPlayer.put(uuid, last);
                            dirty = true;
                            migratedAny = true;
                        }
                    }
                }
            } catch (IllegalArgumentException ignored) {
            }
        }

        if (migratedAny && plugin.getConfig().getBoolean("storage.clear-players-from-config-after-migrate", false)) {
            plugin.getConfig().set("players", null);
            plugin.saveConfig();
        }
    }
}
