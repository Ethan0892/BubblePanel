# BubbleDailyRewards

🎁 **A stunning daily rewards GUI plugin for Purpur/Paper servers!** Give your players something to come back for every day with beautiful, customizable reward panels.

✨ **Why BubbleDailyRewards?**
- 🎨 Full MiniMessage support with hex colors & gradients
- ⏰ Smart UTC-based daily reset system
- 🔑 Seamless crate plugin integration (CrateReloaded, CrazyCrates)
- 🚀 Lightweight & Folia-ready
- 💎 One command, zero hassle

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

Output JAR will be in `build/libs/BubbleDailyRewards-1.1.0.jar`.

## Placeholders (PlaceholderAPI)
If you have PlaceholderAPI installed, BubbleDailyRewards registers these placeholder sets:

- `%bubbledailyrewards_*%` (full name)
- `%bdr_*%` (short alias)

Examples:
- `%bdr_next_reward%` → time until next reset (HH:mm:ss)
- `%bdr_can_claim%` → `true`/`false`

Available placeholders:
- `next_reward` / `next_reset_in` (HH:mm:ss)
- `next_reset` (yyyy-MM-dd HH:mm:ss z)
- `next_reset_epoch` (epoch seconds)
- `timezone`
- `reset_time`
- `today` (uses your configured date format)
- `claimed_today` (true/false)
- `can_claim` (true/false)
- `status` (AVAILABLE/CLAIMED)
- `last_claimed` (or `never`)
- `last_claimed_raw`
- `last_claimed_days_ago` (blank if unknown)

Note: PlaceholderAPI placeholders must include an identifier, so `%next_reward%` by itself won’t work; use `%bdr_next_reward%` instead.

## Install
- Drop the JAR into your server's `plugins/` folder.
- Restart.
- Use `/daily`.

## Admin
- Reload config + data without restarting: `/bdr reload`
- Permission: `bubbledailyrewards.admin` (default: op)

## Config
Player claims are stored in `plugins/BubbleDailyRewards/data.yml` (separate from config).

If you’re upgrading from an older version, the plugin can migrate `players.*` from `config.yml` into `data.yml` automatically (see `storage.*` in config).

### Data format

```yaml
players:
  <uuid>:
    last_reward_claimed: "dd/MM/yyyy"
```

Reset happens automatically at midnight UTC (comparison uses `dd/MM/yyyy` in UTC).

## Notes
If your crates plugin uses different commands, adjust them in `DailyRewardsPanel.java` where the `dispatchCommand` lines are.

Sounds and messages are configurable under `sounds.*` and `messages.*`.
