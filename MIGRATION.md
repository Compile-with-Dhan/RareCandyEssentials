# RareCandyEssentials Migration & Coexistence Guide

Step-by-step instructions for migrating from FTB Essentials, coexisting with FlectonePulse, cutting over completely from FlectonePulse, and running cleanly alongside the rest of the RareCandy Mod Suite.

## 1. Migrating from FTB Essentials

1. Take a full backup of your world directory and `RareCandyAPI` database (`sqlite` file or `mysql` dump).
2. Keep `FTB Essentials` data inside `<world>/ftbessentials/` (or `<world>/data/ftbessentials/`).
3. Run the dry-run scan from console or OP:
   - `/ess import ftb dryrun`
   - Or pass a custom folder: `/ess import ftb dryrun /path/to/world`
4. Review the reported counts (`filesScanned`, `malformedFiles`, `playersFound`, `homesFound`, `warpsFound`, `nicknamesFound`, `conflicts`, `skippedInvalid`).
5. Apply the migration:
   - Skip existing conflicts (recommended first run): `/ess import ftb apply`
   - Replace existing matching homes/warps/nicks: `/ess import ftb apply overwrite`
6. Verify imported warps (`/warps`), player homes (`/homes <player>`), and nicknames (`/realname <query>`).
7. Stop the server, remove the `FTB Essentials` jar from `mods/`, and restart cleanly.

## 2. Coexistence Guide with FlectonePulse

By default, `RareCandyEssentials 1.0.0-rc.2` uses safe settings so it can run side by side with `FlectonePulse` with zero chat or broadcast conflicts:

| Setting (`config/rarecandyessentials/chat_and_broadcasts.json` / `modules.json`) | Coexistence Value | Reason |
| --- | --- | --- |
| `enableChatFormatting` | `false` | Leaves public chat formatting owned by `FlectonePulse`. |
| `enableCustomJoinQuitMessages` | `false` | Leaves join/quit/first-join formatting owned by `FlectonePulse`. |
| `autoBroadcastEnabled` | `false` | Prevents duplicate scheduled announcements. |
| `overrideVanillaMessaging` | `false` | Keeps `/msg`, `/tell`, `/w`, `/m` free for `FlectonePulse` or vanilla. |
| `overrideVanillaMe` | `false` | Keeps `/me` free for `FlectonePulse` or vanilla. |
| `staffChatEnabled` | `true` | Provides `/sc` (`/staffchat`) unless `FlectonePulse` already owns `/sc`. |

If `FlectonePulse` handles AFK, set `"afk": false` under `modules` in `config.json` (or disable AFK inside `FlectonePulse` config).

## 3. Full Cutover from FlectonePulse to RareCandyEssentials

When ready to replace `FlectonePulse` completely:

1. Back up `config/rarecandyessentials/config.json` and your `FlectonePulse` config folder.
2. In `config/rarecandyessentials/chat_and_broadcasts.json` and `modules.json`, enable the desired takeover flags:
   - `"enableChatFormatting": true`
   - `"enableCustomJoinQuitMessages": true`
   - `"autoBroadcastEnabled": true` (optional; review `autoBroadcastIntervalSeconds` and `autoBroadcastMessages`)
   - `"overrideVanillaMessaging": true` (optional; only if you do not rely on vanilla selector syntax in `/msg`)
   - `"overrideVanillaMe": true` (optional)
   - Optionally set `"chatRadius": 100` for local chat (players shout globally with `!` using `rarecandyessentials.chat.shout`).
   - Optionally populate `"groupChatFormats"` keyed by lowercase LuckPerms group name.
3. Under `modules`, ensure `"chat": true`, `"afk": true`, and `"mail": true`.
4. Stop the server, remove the `FlectonePulse` jar from `mods/`, and start the server.
5. Verify chat formatting, `/sc`, `/msg`, `/r`, `/afk`, join/quit messages (including vanished staff suppression), and auto-broadcasts.

## 4. Coexistence with RareCandy Suite Mods

- `RareCandyEcoBridge` (`1.2.0`): Keep `"respectEcoBridge": true` and `"enableRootEcoCommands": false`. `/eco` and `/ecobridge` stay owned by `RareCandyEcoBridge`; all `RareCandyEssentials` economy commands (`/bal`, `/baltop`, `/pay`, `/sell`, `[Buy]`/`[Sell]`/`[Trade]` signs) delegate strictly to `RareCandyAPI` `EconomyHelper`.
- `Impactor`: Works transparently via `RareCandyAPI` `ImpactorEconomyBridge` using offline UUID account lookups.
- `LuckPerms`: Automatically used by `RareCandyAPI` `PermissionHelper` for primary groups, prefixes, suffixes, home limits, per-warp/per-kit nodes, and `groupChatFormats`.
- `Pixelmon 9.4.4`: Battle-guarded teleports, battle-safe `/jail` (`endBattleWithoutXP`), Pixelmon-protected `/killall`/`/butcher`/`/remove`, and `pixelmon:ultra_space` world switching work out of the box.
- `RareCandyRaidBoss` (`3.4.0-alpha.1`): Raid-tagged entities (`pixelmonraid_*`) are always protected from `/killall` and `/butcher`.

## 5. Cutover from SDLink / FlectonePulse Discord Relay

1. Enable `"discord": true` under `modules.values` in `config/rarecandyessentials/modules.json`.
2. Fill `config/rarecandyessentials/discord.json` (following the 6 steps inside `_setup_steps`):
   - Set `connection.enabled` to `true` and `connection.botToken` to your bot token.
   - Enable the Message Content Intent in the Discord Developer Portal (otherwise Gateway stops cleanly with close code `4014`).
   - Set `connection.guildId`, `channels.chatChannelId`, and optional webhook/channel IDs.
3. Run `/ess discord test` from console or OP to verify token validity, channel access, and webhook URLs without printing your token.
4. Confirm `"consoleRelayEnabled"` stays `false` until `"consoleAdminRoleIds"` contains only trusted admin role IDs.
5. Disable Discord relay handlers in `FlectonePulse` or remove the `SDLink` JAR to avoid duplicate messages.
6. Test `/discord link` and `/ess discord status` live.

## 6. Cutover from BetterRTP to Native `/rtp`

1. Configure `random_teleport_rtp` (`rtpAllowedWorlds`, `rtpBlockedBiomes`, `rtpMinRadius`, `rtpMaxRadius`, `rtpCooldownSeconds`, `rtpWarmupSeconds`, `rtpCost`) in `config/rarecandyessentials/teleport_and_homes.json`.
2. Optionally set per-world centers and radii live with `/settpr <minRadius> <maxRadius>`.
3. Grant `rarecandyessentials.rtp` to `default` (and optionally `rarecandyessentials.rtp.anyworld` / `rarecandyessentials.rtp.cooldown.bypass` to staff/VIP).
4. Stop the server, remove the `BetterRTP` jar from `mods/`, and restart cleanly.
5. Verify `/rtp` inside Overworld (world border clamp, ocean/river avoidance, and Nether ceiling safety if enabled).
