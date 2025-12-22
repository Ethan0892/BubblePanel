package com.bubblecraft.bubblepanel;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public class BubbleDailyRewardsPlaceholders extends PlaceholderExpansion {
    private final BubblePanelPlugin plugin;
    private final String identifier;

    public BubbleDailyRewardsPlaceholders(BubblePanelPlugin plugin, String identifier) {
        this.plugin = plugin;
        this.identifier = identifier;
    }

    @Override
    public String getIdentifier() {
        return identifier;
    }

    @Override
    public String getAuthor() {
        if (plugin.getDescription().getAuthors() == null || plugin.getDescription().getAuthors().isEmpty()) {
            return "BubbleCraft";
        }
        return String.join(", ", plugin.getDescription().getAuthors());
    }

    @Override
    public String getVersion() {
        return plugin.getDescription().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public boolean canRegister() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer player, String params) {
        if (params == null) return null;

        DailyRewardsService service = plugin.getDailyService();
        if (service == null) return null;

        String key = params.toLowerCase(Locale.ROOT);
        ZoneId tz = service.zoneId();

        return switch (key) {
            // --- Global (not player-specific) ---
            case "timezone" -> tz.getId();
            case "reset_time" -> plugin.getConfig().getString("daily.time.reset-time", "00:00:00");
            case "next_reward", "next_reset_in" -> service.formatHms(service.timeUntilNextReset(tz));
            case "next_reset" -> service.nextReset(tz).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z"));
            case "next_reset_epoch" -> String.valueOf(service.nextReset(tz).toEpochSecond());
            case "today" -> service.todayString(tz);

            // --- Player-specific ---
            case "claimed_today" -> player == null ? "false" : String.valueOf(service.hasClaimedToday(player.getUniqueId()));
            case "can_claim" -> player == null ? "false" : String.valueOf(!service.hasClaimedToday(player.getUniqueId()));
            case "status" -> {
                if (player == null) yield "UNKNOWN";
                yield service.hasClaimedToday(player.getUniqueId()) ? "CLAIMED" : "AVAILABLE";
            }
            case "last_claimed" -> {
                if (player == null) yield "never";
                String last = service.lastClaimed(player.getUniqueId());
                yield last.isBlank() ? "never" : last;
            }
            case "last_claimed_raw" -> player == null ? "" : service.lastClaimed(player.getUniqueId());
            case "last_claimed_days_ago" -> {
                if (player == null) yield "";
                long days = service.daysSinceLastClaim(player.getUniqueId());
                if (days < 0) yield "";
                yield String.valueOf(days);
            }

            default -> null;
        };
    }
}
