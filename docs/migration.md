# Migration and Coexistence Guide

Step-by-step guides for migrating from `FTB Essentials`, `FlectonePulse`, `SDLink`, and `BetterRTP` to `RareCandyEssentials`.

## 1. Migrating from FTB Essentials

1. Back up your world directory and `RareCandyAPI` database (`sqlite` file or `mysql` dump).
2. Keep `FTB Essentials` data inside `<world>/ftbessentials/` (or `<world>/data/ftbessentials/`).
3. Run a dry-run preview from console or OP:
   - `/ess import ftb dryrun`
   - Or pass a custom folder: `/ess import ftb dryrun /path/to/world`
4. Review reported counts (`filesScanned`, `malformedFiles`, `playersFound`, `homesFound`, `warpsFound`, `nicknamesFound`, `conflicts`, `skippedInvalid`).
5. Apply the import:
   - Skip existing conflicts: `/ess import ftb apply`
   - Replace existing matching rows: `/ess import ftb apply overwrite`
6. Verify `/warps`, `/homes <player>`, and `/realname <query>`.
7. Stop the server, remove the `FTB Essentials` jar from `mods/`, and restart cleanly.

## 2. Coexisting with or Replacing FlectonePulse

By default, `RareCandyEssentials` keeps chat formatting, custom join/quit messages, and auto-broadcasts disabled so it runs cleanly side by side with `FlectonePulse`:

| File | Setting | Coexistence Value |
| --- | --- | --- |
| `config/social.toml` | `[chat_formatting] enable_chat_formatting` | `false` |
| `config/social.toml` | `[join_and_quit] enable_custom_messages` | `false` |
| `config/social.toml` | `[auto_broadcast] enabled` | `false` |
| `config/core.toml` | `[coexistence] override_vanilla_messaging` | `false` |
| `config/core.toml` | `[coexistence] override_vanilla_me` | `false` |

To cut over completely from `FlectonePulse`:

1. Set `enable_chat_formatting = true`, `enable_custom_messages = true`, and optionally `enabled = true` under `[auto_broadcast]` in `config/social.toml`.
2. Optionally set `chat_radius` (`> 0` for local chat) and `[chat_formatting.group_formats]` for LuckPerms group formats.
3. Optionally enable `override_vanilla_messaging = true` and `override_vanilla_me = true` in `config/core.toml`.
4. Stop the server, remove the `FlectonePulse` jar from `mods/`, and restart.

## 3. Cutover from SDLink / FlectonePulse Discord Relay

1. Follow [Discord Setup](discord-setup.md) to configure `config/rarecandyessentials/config/discord.toml`.
2. Set `discord = true` under `[modules]` in `config/core.toml`.
3. Run `/ess discord test` from console to verify token, channels, and webhooks.
4. Disable Discord relay handlers in `FlectonePulse` or remove the `SDLink` jar to prevent duplicate messages.

## 4. Cutover from BetterRTP

1. Configure `[rtp]` (`allowed_worlds`, `blocked_biomes`, `min_radius`, `max_radius`, `cooldown_seconds`, `warmup_seconds`, `cost`) in `config/rarecandyessentials/config/gameplay.toml`.
2. Optionally set per-world centers live with `/settpr <minRadius> <maxRadius>`.
3. Grant `rarecandyessentials.rtp` to `default` (and optionally `rarecandyessentials.rtp.anyworld` / `rarecandyessentials.rtp.cooldown.bypass`).
4. Remove the `BetterRTP` jar from `mods/` and restart cleanly.

## 5. RareCandy Mod Suite Coexistence

- `RareCandyEcoBridge` (`1.2.0`): Keep `respect_ecobridge = true` and `enable_root_eco_commands = false` in `config/core.toml`.
- `Impactor`: Works transparently via `RareCandyAPI` `ImpactorEconomyBridge`.
- `LuckPerms`: Automatically used for groups, prefixes, suffixes, home limits, per-warp/per-kit access, and `group_formats`.
- `Pixelmon 9.4.4`: Battle-guarded teleports, battle-safe `/jail`, Pixelmon-safe `/killall`/`/butcher`/`/remove`, and `pixelmon:ultra_space` switching work out of the box.
- `RareCandyRaidBoss`: Raid-tagged entities (`pixelmonraid_*`) are protected from `/killall` and `/butcher`.
