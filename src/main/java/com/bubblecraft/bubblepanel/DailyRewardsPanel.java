package com.bubblecraft.bubblepanel;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class DailyRewardsPanel implements Listener {
    private final BubblePanelPlugin plugin;
    private final String cfgRoot = "daily";
    private final Map<UUID, Inventory> open = new HashMap<>();
    private final Map<UUID, Integer> refreshTasks = new HashMap<>();

    public DailyRewardsPanel(BubblePanelPlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player p) {
        String title = plugin.getConfig().getString(cfgRoot + ".gui.title");
        int rows = Math.max(1, Math.min(6, plugin.getConfig().getInt(cfgRoot + ".gui.rows", 3)));
        Material fillMat = matOrAir(plugin.getConfig().getString(cfgRoot + ".gui.fill", "AIR"));
        Inventory inv = Bukkit.createInventory(p, rows * 9, MiniMsg.parse(title != null ? title : "<green>Daily"));
        // layout fill with empty
        if (fillMat != Material.AIR) {
            ItemStack fillItem = new ItemStack(fillMat);
            for (int i = 0; i < inv.getSize(); i++) inv.setItem(i, fillItem);
        }
        // slot 13
        int slot = plugin.getConfig().getInt(cfgRoot + ".gui.slot", 13);
        if (slot >= 0 && slot < inv.getSize()) inv.setItem(slot, buildSlot(p));
        p.openInventory(inv);
        open.put(p.getUniqueId(), inv);
    startRefreshTask(p);
    }

    private ItemStack buildSlot(Player p) {
        ZoneId tz = zoneId();
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern(plugin.getConfig().getString(cfgRoot + ".time.date-format", "dd/MM/yyyy")).withZone(tz);
        String last = plugin.getConfig().getString("players." + p.getUniqueId() + ".last_reward_claimed", "");
        String today = fmt.format(ZonedDateTime.now(tz));
        boolean claimed = today.equals(last);
        if (claimed) {
            Material m = matOr(Material.BARRIER, cfgRoot + ".gui.claimed.material");
            ItemStack barrier = new ItemStack(m);
            ItemMeta meta = barrier.getItemMeta();
            String name = plugin.getConfig().getString(cfgRoot + ".gui.claimed.name", "<red>You have already claimed the reward today!");
            meta.displayName(MiniMsg.parse(name));
            List<Component> lore = new ArrayList<>();
            List<String> loreCfg = plugin.getConfig().getStringList(cfgRoot + ".gui.claimed.lore");
            if (loreCfg != null) {
                for (String line : loreCfg) {
                    line = line.replace("{countdown}", countdown(tz))
                               .replace("{tz}", tz.getId());
                    lore.add(MiniMsg.parse(line));
                }
            }
            meta.lore(lore);
            barrier.setItemMeta(meta);
            return barrier;
        } else {
            Material m = matOr(Material.CHEST, cfgRoot + ".gui.base.material");
            ItemStack chest = new ItemStack(m);
            ItemMeta meta = chest.getItemMeta();
            String name = plugin.getConfig().getString(cfgRoot + ".gui.base.name", "<dark_purple>Claim Daily Reward");
            meta.displayName(MiniMsg.parse(name));
            List<Component> lore = new ArrayList<>();
            List<String> loreCfg = plugin.getConfig().getStringList(cfgRoot + ".gui.base.lore");
            if (loreCfg != null) for (String line : loreCfg) lore.add(MiniMsg.parse(line));
            meta.lore(lore);
            chest.setItemMeta(meta);
            return chest;
        }
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        HumanEntity who = e.getWhoClicked();
        if (!(who instanceof Player p)) return;
        Inventory inv = open.get(p.getUniqueId());
        if (inv == null) return;
        if (!Objects.equals(inv, e.getInventory())) return;
        e.setCancelled(true);
        int slot = plugin.getConfig().getInt(cfgRoot + ".gui.slot", 13);
        if (e.getRawSlot() == slot) {
            String path = "players." + p.getUniqueId() + ".last_reward_claimed";
            ZoneId tz = zoneId();
            DateTimeFormatter fmt = DateTimeFormatter.ofPattern(plugin.getConfig().getString(cfgRoot + ".time.date-format", "dd/MM/yyyy")).withZone(tz);
            String todayGmt = fmt.format(ZonedDateTime.now(tz));
            String last = plugin.getConfig().getString(path, "");
            if (!todayGmt.equals(last)) {
                // Set last claimed date
                plugin.getConfig().set(path, todayGmt);
                plugin.saveConfig();
                // Execute configured reward commands
                String name = p.getName();
                List<String> cmds = plugin.getConfig().getStringList(cfgRoot + ".rewards.commands");
                if (cmds == null || cmds.isEmpty()) cmds = Collections.singletonList("cc give virtual daily 1 {player}");
                for (String cmd : cmds) {
                    cmd = cmd.replace("{player}", name);
                    Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
                }
                p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.2f);
                // refresh
                inv.setItem(slot, buildSlot(p));
            } else {
                p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1f, 0.5f);
            }
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        open.remove(id);
        Integer taskId = refreshTasks.remove(id);
        if (taskId != null) Bukkit.getScheduler().cancelTask(taskId);
    }

    private void startRefreshTask(Player p) {
        UUID id = p.getUniqueId();
        // cancel old
        Integer exist = refreshTasks.remove(id);
        if (exist != null) Bukkit.getScheduler().cancelTask(exist);
        int taskId = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            Inventory inv = open.get(id);
            if (inv == null) return;
            if (!(p.getOpenInventory() != null && Objects.equals(p.getOpenInventory().getTopInventory(), inv))) return;
            int slot = plugin.getConfig().getInt(cfgRoot + ".gui.slot", 13);
            inv.setItem(slot, buildSlot(p));
        }, 20L, 20L).getTaskId();
        refreshTasks.put(id, taskId);
    }

    private String countdown(ZoneId tz) {
        LocalTime reset = LocalTime.parse(plugin.getConfig().getString(cfgRoot + ".time.reset-time", "00:00:00"));
        ZonedDateTime now = ZonedDateTime.now(tz);
        ZonedDateTime nextReset = now.with(reset);
        if (!now.isBefore(nextReset)) nextReset = nextReset.plusDays(1);
        Duration d = Duration.between(now, nextReset);
        long secs = Math.max(0, d.getSeconds());
        long h = secs / 3600;
        long m = (secs % 3600) / 60;
        long s = secs % 60;
        return String.format("%02d:%02d:%02d", h, m, s);
    }

    private ZoneId zoneId() {
        String id = plugin.getConfig().getString(cfgRoot + ".time.timezone", "UTC");
        try { return ZoneId.of(id); } catch (Exception e) { return ZoneOffset.UTC; }
    }

    private Material matOr(Material def, String path) {
        String s = plugin.getConfig().getString(path);
        if (s == null) return def;
        Material m = Material.matchMaterial(s);
        return m != null ? m : def;
    }

    private Material matOrAir(String s) {
        if (s == null) return Material.AIR;
        Material m = Material.matchMaterial(s);
        return m != null ? m : Material.AIR;
    }
}
