# BubblePanel

A lightweight Purpur/Paper plugin that provides a Daily Rewards panel, replacing a CommandPanels UI.

- Minecraft: 1.21.x (compiled against Paper API 1.21.3)
- Command: `/daily` (aliases: `/dailyreward`, `/rewards`)
- Tracks claims per-player by UTC/GMT day

## Features
- Inventory GUI with your styled title
- Slot 13 toggles between Claim and Already-claimed barrier
- On claim: marks date in config and dispatches crate key commands for common crate plugins
- Uses MiniMessage for color/hex/bold tags (like `<#RRGGBB>`, `<b>`, `<dark_purple>`, etc.)

## Build
Use Java 21.

```powershell
# From workspace root
.
./gradlew.bat build
```

Output JAR will be in `build/libs/BubblePanel-0.1.0.jar`.

## Install
- Drop the JAR into your server's `plugins/` folder.
- Restart.
- Use `/daily`.

## Config
Player claims are stored in `plugins/BubblePanel/config.yml` under:

```yaml
players:
  <uuid>:
    last_reward_claimed: "dd/MM/yyyy"
```

Reset happens automatically at midnight UTC (comparison uses `dd/MM/yyyy` in UTC).

## Notes
If your crates plugin uses different commands, adjust them in `DailyRewardsPanel.java` where the `dispatchCommand` lines are.
