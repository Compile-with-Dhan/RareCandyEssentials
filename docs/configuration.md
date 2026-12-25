# Configuration Reference

All configuration lives inside `config/rarecandyessentials/` as 7 clubbed TOML files under `config/`, per-kit files under `kits/`, plus `lang/messages.toml`. Each file includes `config_version = 1` and concise `#` comments. Missing keys auto-merge on upgrade without overwriting user values or comments.

## `config/core.toml`

- `debug`: Enables verbose troubleshooting logs in `logs/latest.log`.
- `[database]`: Backend hint (`SQLITE` or `MYSQL`) and `sqlite_file` path relative to `config/rarecandyessentials/`. The shared HikariCP pool is owned by `RareCandyAPI`.
- `[modules]`: All 16 module toggles (`core` locked `true`, `discord` default `false`, rest `true`). Restart required after toggling a module.
- `[permissions]`:
  - `strict_luckperms_mode = true`: When LuckPerms is installed, `UNDEFINED` nodes deny non-OP players by default instead of falling back to OP `0`.
  - `strict_luckperms_op_bypass = true`: Keeps console and server OPs able to run commands even without explicit LuckPerms grants.
- `[coexistence]`:
  - `respect_ecobridge = true`: Leaves `/eco` and `/ecobridge` owned by `RareCandyEcoBridge`.
  - `enable_root_eco_commands = false`: Only enable when `RareCandyEcoBridge` is absent.
  - `override_vanilla_tell = false` and `override_vanilla_say = false`: Opt-in overrides for `/tell` and formatted `/say` (`/etell` and `/esay` are always registered).
  - `override_vanilla_*`: Default `false` to protect command blocks and vanilla selectors (`@p`, `@a`).
- `[gui]`: `homes_gui_default`, `warps_gui_default`, `staff_gui_enabled`.

## `config/gameplay.toml`

- `[teleport]`: Warmups (including dedicated `spawn_warmup_seconds = 0` for instant `/spawn`), cooldowns, move-cancel distance, safe-landing search, Pixelmon battle guard, TPA expiry, `/jump` and `/thru` limits.
- `[homes_and_warps]`: `default_max_homes` (scale higher via `rarecandyessentials.sethome.multiple.<N>`), `block_unsafe_sethome = true`, `block_unsafe_home_teleport = true`, `per_warp_permission`, spawn flags.
- `[back]`: `save_on_teleport`, `save_on_death`, `split_back_permissions = true` (`back.onteleport` OP `0` vs `back.ondeath` OP `2`).
- `[rtp]` and `[rtp.centers]`: Random teleport settings and per-world centers updated in-place by `/settpr`.
- `[utility]`: First-join kit, kit preview GUI, speed limits, god mode, heal/feed/repair cooldowns, unsafe enchant cap, rename/lore limits, powertool cooldown, break distance, unlimited items, default give amount.
- `[entity_safety]`: Keep `protect_pixelmon_on_killall`, `protect_named`, `protect_tamed_and_leashed`, and `protect_display_and_holograms` set to `true`.
- `[world_tools]`: `max_spawn_mob_count`, `fun_commands_break_blocks` (keep `false`), `ice_snow_max_radius`.
- `[death_and_respawn]`: `keep_inv_permission_enabled`, `keep_xp_permission_enabled`, `respawn_priority` (`BED_THEN_SPAWN` | `SPAWN_ALWAYS` | `VANILLA`).

## `config/social.toml`

- `[chat_formatting]` and `[chat_formatting.group_formats]`: `enable_chat_formatting` (default `false` for `FlectonePulse` safety), `chat_format`, `chat_radius` (`0` global, `>0` local with `!` shout), `say_format` and `relay_say_to_discord` for `/esay`/`/say`, lowercase LuckPerms group overrides.
- `[join_and_quit]`: Custom join/quit/first-join messages (vanished staff stay hidden).
- `[staff_chat]`: `/staffchat` (`/sc`) toggle and send settings, plus `chat_trigger_prefix` (default `"#"` for instant staff chat messages).
- `[tablist]`: Optional lightweight server-side tablist formatter (`enable_tablist_formatting = false`, `auto_disable_mod_ids = ["tab"]`, `tablist_format`, `afk_tag`). Auto-disables cleanly when any listed conflicting tablist mod is loaded; refreshes live on AFK toggles, `/nick`, `/ess reload`, and LuckPerms rank/meta changes.
- `[auto_broadcast]`: Repeating announcements.
- `[social_and_afk]`: MOTD on join, help pagination, nicknames, AFK auto/kick timers, mail limits, `/near` radius, social prefixes.
- `[moderation]`: Default ban/kick/mute/jail reasons, blocked/allowed command lists, vanish options (including `vanish_silent_container_peek`), standalone HTTPS webhook, history pagination.
- `[command_cooldowns]` and `[command_cooldowns.commands]`: Generic per-command cooldowns.

## `config/economy.toml`

- `[economy]`: Default currency, `/pay` bounds/cooldown/confirm threshold, offline pay, async `/baltop` cache.
- `[command_costs]` and `[command_costs.commands]`: Per-command economy charges.
- `[signs]`: All 16 sign types, use cooldown, explosion protection, sneak-break protection. See [Signs and Economy](signs-and-economy.md).
- `[worth_and_sell]`: `sell_protect_custom_items`, `sell_gui_enabled`.
- `[worth_prices]`: Sorted `"modid:item_id" = "price"` table edited live by `/setworth`.

## `config/discord.toml`

Isolated from other configs so you can share gameplay/social/economy files without leaking tokens or webhook URLs. Includes `[chat_and_commands].allow_chat_commands_in_staff_channel`, `log_discord_chat_to_console`, `[presence_and_topic].offline_topic_template` (applied on shutdown with a 3-second timeout, `""` disables), `{total_joined_server}` across presence/topic templates, and `[console_commands]` with `[console_commands.role_permissions]` per-role RBAC and `global_blocked_commands` for prefixed command-to-console execution with captured output replies. See [Discord Setup](discord-setup.md).

## `config/kits.toml` and `kits/<id>.toml`

Global kit settings (`enabled`, `skip_category_menu_when_single`, `default_require_inventory_space`, `drop_overflow_items`, `default_currency`) and category definitions (`[categories.starter]`, `[categories.rank]`, `[categories.gym]`, `[categories.event]`, plus custom categories). Individual kits live in `kits/<id>.toml` with shorthand or lossless 1.21.1 SNBT items and command rewards. See [Categorized Kits](kits.md).

## `config/custom_commands.toml`

Wraps Pixelmon or third-party commands behind LuckPerms nodes, cooldowns, battle guards, economy costs, and typed argument validation (`player`, `int(min..max)`, `word`, `greedy`). Includes 4 disabled starter examples (`endbattle`, `pokehealme`, `openpc`, `checkslot`). See [Custom Commands](custom-commands.md).

## `lang/messages.toml`

Localized chat messages across 13 tables (`[general]`, `[teleport]`, `[homes_and_warps]`, `[rtp]`, `[chat]`, `[moderation]`, `[kits]`, `[utility]`, `[world]`, `[economy]`, `[signs]`, `[discord]`, `[custom_commands]`). Supports `&0`-`&f`, formatting codes, `&#RRGGBB` / `<#RRGGBB>` hex colors, and `{placeholders}`.
