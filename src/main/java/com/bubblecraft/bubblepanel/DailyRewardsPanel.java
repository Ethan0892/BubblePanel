package com.bubblecraft.bubblepanel;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.time.ZoneId;
import java.util.*;

public class DailyRewardsPanel implements Listener {
    private final BubblePanelPlugin plugin;
    private final DailyRewardsService service;
    private final String cfgRoot = "daily";
    private final Map<UUID, Inventory> open = new HashMap<>();
    private final Map<UUID, Integer> refreshTasks = new HashMap<>();

    public DailyRewardsPanel(BubblePanelPlugin plugin) {
        this.plugin = plugin;
        this.service = plugin.getDailyService();
    }

    public void open(Player p) {
        if (!plugin.getConfig().getBoolean(cfgRoot + ".enabled", true)) return;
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
        playSound(p, "sounds.gui-open", null, 1f, 1f);
        startRefreshTask(p);
    }

    private ItemStack buildSlot(Player p) {
        ZoneId tz = service.zoneId();
        boolean claimed = service.hasClaimedToday(p.getUniqueId());
        String countdown = plugin.getConfig().getBoolean(cfgRoot + ".time.countdown", true) ? service.countdown() : "";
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
                    line = line.replace("{countdown}", countdown)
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
            if (loreCfg != null) {
                for (String line : loreCfg) {
                    line = line.replace("{countdown}", countdown)
                               .replace("{tz}", tz.getId());
                    lore.add(MiniMsg.parse(line));
                }
            }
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
            ZoneId tz = service.zoneId();
            if (!service.hasClaimedToday(p.getUniqueId())) {
                // Set last claimed date in data.yml
                plugin.getDataStore().setLastClaimed(p.getUniqueId(), service.todayString(tz));
                // Execute configured reward commands
                String name = p.getName();
                String uuid = p.getUniqueId().toString();
                String world = p.getWorld().getName();
                List<String> cmds = plugin.getConfig().getStringList(cfgRoot + ".rewards.commands");
                if (cmds == null || cmds.isEmpty()) cmds = Collections.singletonList("cc give virtual daily 1 {player}");
                boolean runAsPlayer = plugin.getConfig().getBoolean(cfgRoot + ".rewards.run-as-player", false);
                for (String cmd : cmds) {
                    cmd = cmd.replace("{player}", name)
                             .replace("{uuid}", uuid)
                             .replace("{world}", world);
                    if (cmd.startsWith("/")) cmd = cmd.substring(1);
                    if (runAsPlayer) {
                        Bukkit.dispatchCommand(p, cmd);
                    } else {
                        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
                    }
                }
                playSound(p, "sounds.claim-success", Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.2f);
                sendMessage(p, "messages.claim-success", "<green>You claimed your daily reward!");
                boolean closeOnClaim = plugin.getConfig().getBoolean(cfgRoot + ".gui.close-on-claim", false);
                if (closeOnClaim) {
                    p.closeInventory();
                }
                // refresh
                inv.setItem(slot, buildSlot(p));
            } else {
                playSound(p, "sounds.already-claimed", Sound.BLOCK_NOTE_BLOCK_BASS, 1f, 0.5f);
                String countdown = plugin.getConfig().getBoolean(cfgRoot + ".time.countdown", true) ? service.countdown() : "";
                sendMessage(p, "messages.already-claimed", "<yellow>You have already claimed today! Next in <aqua>{countdown}")
                        .replace("{countdown}", countdown);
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
        long intervalTicks = Math.max(0L, plugin.getConfig().getLong(cfgRoot + ".gui.refresh-interval-ticks", 20L));
        if (intervalTicks <= 0L) return;

        int taskId = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            Inventory inv = open.get(id);
            if (inv == null) return;
            if (!(p.getOpenInventory() != null && Objects.equals(p.getOpenInventory().getTopInventory(), inv))) return;
            int slot = plugin.getConfig().getInt(cfgRoot + ".gui.slot", 13);
            inv.setItem(slot, buildSlot(p));
        }, intervalTicks, intervalTicks).getTaskId();
        refreshTasks.put(id, taskId);
    }

    public void refreshAllOpen() {
        int slot = plugin.getConfig().getInt(cfgRoot + ".gui.slot", 13);
        for (UUID uuid : new ArrayList<>(open.keySet())) {
            Player p = Bukkit.getPlayer(uuid);
            if (p == null) continue;
            Inventory inv = open.get(uuid);
            if (inv == null) continue;
            if (slot >= 0 && slot < inv.getSize()) {
                inv.setItem(slot, buildSlot(p));
            }
        }
    }

    private String message(String path, String fallback) {
        String prefix = plugin.getConfig().getString("messages.prefix", "");
        String raw = plugin.getConfig().getString(path, fallback);
        if (raw == null) raw = fallback;
        return raw.replace("{prefix}", prefix);
    }

    private String sendMessage(Player p, String path, String fallback) {
        String msg = message(path, fallback);
        if (!msg.isBlank()) {
            p.sendMessage(MiniMsg.parse(msg));
        }
        return msg;
    }

    private void playSound(Player p, String basePath, Sound def, float defVol, float defPitch) {
        boolean enabled = plugin.getConfig().getBoolean(basePath + ".enabled", true);
        if (!enabled) return;

        Sound sound = def;
        String soundName = plugin.getConfig().getString(basePath + ".sound");
        if (soundName != null && !soundName.isBlank()) {
            try {
                sound = Sound.valueOf(soundName);
            } catch (IllegalArgumentException ignored) {
            }
        }
        if (sound == null) return;

        float vol = (float) plugin.getConfig().getDouble(basePath + ".volume", defVol);
        float pitch = (float) plugin.getConfig().getDouble(basePath + ".pitch", defPitch);
        p.playSound(p.getLocation(), sound, vol, pitch);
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
