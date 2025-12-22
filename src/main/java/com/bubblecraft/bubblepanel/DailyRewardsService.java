package com.bubblecraft.bubblepanel;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

public class DailyRewardsService {
    private final BubblePanelPlugin plugin;
    private final DailyRewardsDataStore data;

    public DailyRewardsService(BubblePanelPlugin plugin, DailyRewardsDataStore data) {
        this.plugin = plugin;
        this.data = data;
    }

    public ZoneId zoneId() {
        String id = plugin.getConfig().getString("daily.time.timezone", "UTC");
        try {
            return ZoneId.of(id);
        } catch (Exception ignored) {
            return ZoneOffset.UTC;
        }
    }

    public String datePattern() {
        String pattern = plugin.getConfig().getString("daily.time.date-format", "dd/MM/yyyy");
        if (pattern == null || pattern.isBlank()) return "dd/MM/yyyy";
        return pattern;
    }

    public String todayString(ZoneId tz) {
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern(datePattern()).withZone(tz);
        return fmt.format(ZonedDateTime.now(tz));
    }

    public boolean hasClaimedToday(UUID uuid) {
        ZoneId tz = zoneId();
        String last = data.getLastClaimed(uuid);
        if (last == null || last.isBlank()) return false;
        return todayString(tz).equals(last);
    }

    public String lastClaimed(UUID uuid) {
        String last = data.getLastClaimed(uuid);
        return last == null ? "" : last;
    }

    public long daysSinceLastClaim(UUID uuid) {
        String last = lastClaimed(uuid);
        if (last.isBlank()) return -1;
        try {
            LocalDate lastDate = LocalDate.parse(last, DateTimeFormatter.ofPattern(datePattern()));
            LocalDate today = ZonedDateTime.now(zoneId()).toLocalDate();
            return java.time.temporal.ChronoUnit.DAYS.between(lastDate, today);
        } catch (Exception ignored) {
            return -1;
        }
    }

    public ZonedDateTime nextReset(ZoneId tz) {
        ZonedDateTime now = ZonedDateTime.now(tz);
        LocalTime reset;
        try {
            reset = LocalTime.parse(plugin.getConfig().getString("daily.time.reset-time", "00:00:00"));
        } catch (Exception e) {
            reset = LocalTime.MIDNIGHT;
        }
        ZonedDateTime next = now.with(reset);
        if (!now.isBefore(next)) next = next.plusDays(1);
        return next;
    }

    public Duration timeUntilNextReset(ZoneId tz) {
        return Duration.between(ZonedDateTime.now(tz), nextReset(tz));
    }

    public String formatHms(Duration d) {
        long secs = Math.max(0, d.getSeconds());
        long h = secs / 3600;
        long m = (secs % 3600) / 60;
        long s = secs % 60;
        return String.format("%02d:%02d:%02d", h, m, s);
    }

    public String countdown() {
        ZoneId tz = zoneId();
        return formatHms(timeUntilNextReset(tz));
    }
}
