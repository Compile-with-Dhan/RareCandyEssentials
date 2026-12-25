# Changelog

All notable changes to `RareCandyEssentials` are documented here.

## 1.2.0-rc.4 - Batch 2 Categorized Kits & Custom Commands Pixelmon Bridge

- Added PlayerKits 2-style categorized kit system (`config/kits.toml` + `kits/<id>.toml`) with 4 default categories (`starter`, `rank`, `gym`, `event`) and 3 starter example kits (`starter.toml`, `rank_vip.toml`, `gym_badge_1.toml`) seeded only when `kits/` is empty and no legacy database kits exist.
- Added automatic legacy `rce_kits` export migration to `kits/<id>.toml` (category `starter`) while preserving `rce_kit_claims` as persistent claim/cooldown storage plus `deleteKitClaim*` and `deleteAllKitClaimsForPlayer*` for `/kit reset`.
- Added `KitItemSerializer` supporting both hand-editable shorthand strings (`"pixelmon:ultra_ball x10"`) and lossless 1.21.1 SNBT entries (`ItemStack.CODEC` + `NbtOps`), gracefully skipping uninstalled mod items.
- Added `KitCategoryGui`, upgraded `KitListGui` (status badges, cost `ConfirmGui`, back button), upgraded `KitPreviewGui` (non-takeable items, Command Rewards info slot, Claim & Back buttons), and `KitEditorGui` (`/kit edit <id>`).
- Expanded `/kit` admin suite (`create`, `setitems`, `setcategory`, `setcooldown`, `setcost`, `setonetime`, `setfirstjoin`, `seticon`, `addcmd`, `clearcmds`, `edit`, `delete`, `give`, `reset`, `category create|delete`) and `/kits <category>` with `PlayerLookupService` fuzzy lookup.
- Added `custom_commands.toml` Pixelmon and third-party command bridge (`CustomCommandConfig`, `CustomCommandValidator`, `CustomCommandService`) with 4 disabled starter examples (`endbattle`, `pokehealme`, `openpc`, `checkslot`), typed Brigadier args (`player`, `int(min..max)`, `word`, `greedy`), strict selector/control-char sanitization, LuckPerms `strict_luckperms_mode` gating, battle guards, cooldowns, refundable economy costs, recursion depth guard, console audit logging, and `/ess customcommands` (`/ess cc`).
- Registered static `PermissionNode<Boolean>` entries (`kit.admin`, `kit.cooldown.bypass`, `kit.cost.bypass`, `custom.cooldown.bypass`, `custom.cost.bypass`), added `docs/kits.md`, `docs/custom-commands.md`, `CategorizedKitsTest`, `CustomCommandBridgeTest`, and updated `docs/getting-started.md`, `docs/configuration.md`, `docs/permissions.md`, `README.md`, and `Testing.md` (`B2-01`..`B2-06`).

## 1.2.0-rc.3 - Batch 1 Live QA Fixes, Strict LuckPerms Mode, Admin QoL & Staff Chat

- Added `HomeSafetyValidator` blocking lava, fire, soul fire, magma, powder snow, cactus, wither rose, sweet berry bush, campfires, suffocating head blocks, open void, and >3-block mid-air gaps on `/sethome` (`block_unsafe_sethome`, bypass `rarecandyessentials.sethome.unsafe`) and blocking unsafe saved destinations on `/home` teleport (`block_unsafe_home_teleport`, bypass `rarecandyessentials.home.unsafe`).
- Fixed `/baltop` root causes: normalized short vs namespaced currency keys (`dollars` <-> `impactor:dollars`), shared in-flight refresh futures, merged online + `rce_users` + Impactor bulk account UUIDs with offline profile/DB name resolution, added `/baltop refresh` (OP 2), and logged async errors instead of dropping replies silently.
- Added shared fuzzy `PlayerLookupService` (`EXACT_ONLINE`, `FUZZY_ONLINE`, `EXACT_OFFLINE`, `FUZZY_OFFLINE`, `AMBIGUOUS`, `NEVER_JOINED`) wired across `/playtime`, `/seen`, `/whois`, `/bal`, `/pay`, `/tpoff`, `/tpoffline`, `/msg`, `/tell`, `/tpa`, `/tpahere`, `/etp`, `/heal`, and `/feed`, preventing phantom accounts and distinguishing never-joined vs offline players.
- Added `core.toml` `[permissions]` with `strict_luckperms_mode = true` and `strict_luckperms_op_bypass = true` so `UNDEFINED` LuckPerms nodes deny non-OP players by default when LuckPerms is installed.
- Added `gameplay.toml` `[teleport].spawn_warmup_seconds = 0` for instant `/spawn` independent of general `warmup_seconds`, and cleaned default spawn messages so `(default)` is never printed.
- Added `DiscordRestClient.parseDiscordError(httpStatus, body)` with actionable hints for `50001`, `50013`, `10003`, `10011`, webhook path redaction, and upgraded `/ess discord test` diagnostics.
- Added ANSI SQLite + MySQL migration `v19` ensuring `rce_users` `last_world`/`last_x`/`last_y`/`last_z`/`last_yaw`/`last_pitch` columns exist, persisted logout coordinates on disconnect and server shutdown, and upgraded `/tpoff` + `/tpoffline` with `playerdata/<uuid>.dat` NBT fallback.
- Added `/tell` (`override_vanilla_tell`), `/esay`, and `/say` (`override_vanilla_say`, `say_format`, `relay_say_to_discord`), plus `/sc` toggle mode and `social.toml` `[staff_chat].chat_trigger_prefix = "#"` at `EventPriority.HIGH` (canceling public chat and auto-clearing toggles if permission is lost).
- Registered 5 new static `PermissionNode<Boolean>` entries (`sethome.unsafe`, `home.unsafe`, `tpoff`, `tell`, `say`) and added `HomeSafetyValidatorTest`, `PlayerLookupServiceTest`, `BaltopServiceTest`, and `Batch1FeaturesTest`.
- Added `DiscordTextFormatter` with LuckPerms `{prefix}`, `{suffix}`, and `{group}` resolution and strict MC color/hex stripping (preserving `[Owner]`/`[VIP]` brackets, webhook `discord`/`clyde` sanitization and 80-char clamp, guild nickname 32-char clamp) wired into bot chat, webhook usernames, staff chat relay, and nickname sync (`mc_to_discord_bot_format`, `mc_to_discord_webhook_name_format`, `mc_to_discord_staff_format`).
- Added optional auto-disabling server-side `[tablist]` formatter (`TablistService`, `TablistListener`, `LuckPermsTablistBridge`) with `enable_tablist_formatting = false`, `auto_disable_mod_ids = ["tab"]`, live refresh on AFK/nick/reload/LuckPerms `UserDataRecalculateEvent`, and status reporting in `/ess info` and `/ess dump`. Added `DiscordTextFormatterTest` and `TablistPolicyTest`.

## 1.2.0-rc.2 - Folder-Separated Clubbed NightConfig TOML Config & Website Docs

- Refactored configuration to 5 clubbed TOML files under `config/rarecandyessentials/config/` (`core.toml`, `gameplay.toml`, `social.toml`, `economy.toml` with `[worth_prices]`, and isolated `discord.toml`) plus `lang/messages.toml` (all 316 message keys across 12 tables), backed by NeoForge `21.1.248` built-in NightConfig (`3.8.3`) with zero extra dependencies and zero `jarJar` entries.
- Separated runtime directories cleanly under `config/rarecandyessentials/`: `config/`, `lang/`, `data/`, `dumps/`, and on-demand `backups/` (for `<file>.toml.corrupt-<timestamp>.bak` recovery so `config/` and `lang/` never get cluttered).
- Added `config_version = 1` and concise 1-2 line `#` comments across all 6 bundled templates under `src/main/resources/defaults/rarecandyessentials/`, automatic missing-key merge on upgrade, and comment-preserving saves on `/settpr` (`config/gameplay.toml`), `/setworth` (`config/economy.toml` `[worth_prices]` sorted), `/ess module`, and `/ess debug` (`config/core.toml`).
- Removed `00_START_HERE_GUIDE.txt` and JSON `_guide` hacks; added 6 website-ready guides under `docs/`: `getting-started.md`, `configuration.md`, `discord-setup.md`, `signs-and-economy.md`, `permissions.md`, and `migration.md`.
- Kept 100% of runtime settings, snapshot getters, `/ess reload` per-file status, and `/ess dump` secret redaction (`bot_token`, webhooks, DB passwords) intact.
- Added `TomlConfigSystemTest` verifying exact folder layout (zero loose root files), NightConfig parsing, comment preservation across `/settpr`/`/setworth`, missing-key auto-merge, isolated `backups/` recovery, and dump redaction.

## 1.2.0-rc.1 - Phase 10 (RTP, Final Core Parity, Visual GUIs, and DiscordSRV Power-User Pack)

- Added native random teleport (`RtpService`, `RtpCommands`): `/rtp [world]`, `/tpr [world]`, `/settpr <minRadius> <maxRadius>` with world allowlist, biome denylist, world border clamping, Nether ceiling guard, battle guard, warmup/cooldown, and optional economy charge with refund on failure or cancel.
- Added final EssentialsX core parity: `/renamehome <old> <new>`, `/home bed`, split `/back` permissions (`splitBackPermissions`, `back.onteleport` OP 0 / `back.ondeath` OP 2), `/clearinventoryconfirmtoggle` (`/ciconfirmtoggle`, migration `v18` `rce_user_ci_confirm`), and `/ess dump` (`DiagnosticsDumpService` with secret redaction).
- Added visual `RareCandyGui` browsers: `HomeBrowserGui` (`/homes gui`), `WarpBrowserGui` (`/warps gui`), and `StaffPlayerBrowserGui` (`/staffgui`), with configurable `homesGuiDefault`, `warpsGuiDefault`, and `staffGuiEnabled`.
- Added pure JDK 21 DiscordSRV Power-User Pack: migration `v17` (`rce_discord_link_rewards`, permanent anti-farming table keyed by UUID + unique Discord ID), one-time link rewards (currency + optional kit), offline link-code redemption, Discord chat commands (`!list`/`!online`, `!tps`/`!status`, `!whois`), `/discord broadcast <chat|staff|channelId> <message>`, `/discord resync [player]`, rate-limited channel topic updater (clamped `>=600s`, skips unchanged text), opt-in Discord nickname sync, opt-in MC <-> Discord ban sync, and opt-in link-to-join gate with async role check.
- Registered all 13 new static `PermissionNode<Boolean>` entries via `EssentialsPermissionNodes` and updated `PERMISSIONS.md`, `MIGRATION.md` (BetterRTP cutover), `README.md`, `ROADMAP.md`, and `Testing.md` (`P10-01`..`P10-08`).

## 1.1.0-rc.1 - Phase 9 (Pure JDK 21 Discord Bridge & PermissionNode Registration)

- Registered all static `rarecandyessentials.*` permission nodes via NeoForge `PermissionGatherEvent.Nodes` (`EssentialsPermissionNodes`) for LuckPerms `/lp editor` auto-discovery.
- Removed `ADMIN`/wildcard pre-check fallbacks in `EssentialsPermissions` so explicit LuckPerms negations are always respected even on OP 2 accounts.
- Added pure JDK 21 DiscordSRV-style bridge (`com.rarecandy.essentials.discord.*`) behind `modules.discord` (default `false`) and `config/rarecandyessentials/discord.json` with zero external libraries and zero `jarJar` entries.
- Added ANSI SQLite + MySQL migration `v16` (`rce_discord_links`), `DiscordRestClient` (REST v10 + webhooks + HTTP 429 retry + diagnostics), `DiscordGatewayClient` (WebSocket v10 + heartbeat + resume + exponential backoff + fatal close code guard `4004`/`4010`/`4013`/`4014`), `DiscordConsoleAppender` (Log4j2 bounded batcher with ANSI strip & secret redaction), `DiscordBridgeService` (2-way chat, staff chat, HelpOp, vanish-aware join/quit/death/advancement embeds, moderation embeds, 60s presence, account linking, optional LuckPerms role sync, remote console role gating), `DiscordCommands` (`/discord [status|link|unlink]`), `/ess discord <status|test|reload>`, and `%ess_discord_linked%`.
- Updated `PERMISSIONS.md`, `MIGRATION.md` (SDLink / FlectonePulse Discord cutover), `README.md`, `ROADMAP.md`, and `Testing.md` (`P9-01`..`P9-06`).

## 1.0.0-rc.2 - Parity Closure & FlectonePulse Cutover

- Added `CommandCooldownService` (generic per-command cooldowns with namespace stripping and `commandcooldown.bypass[.<label>]`).
- Added `StaffChatAndBroadcastService` (`/staffchat` `/sc` toggle & send, sequential/random scheduled auto-broadcasts).
- Added group-specific chat formats (`groupChatFormats`), local chat radius (`chatRadius`) with `!` global shout prefix, and customizable vanish-aware join/quit/first-join messages (`enableCustomJoinQuitMessages`).
- Added `/playtime [player]`, `/tpoffline <player>`, `/tpaall`, `/editsign <1-4> <text>` (protecting registered Essentials signs), `/nv` (`/nightvision`), and classic aliases `/showkit`, `/togglejail`, `/head`, `/flyspeed`, `/walkspeed`, `/tpacancel`.
- Added 16th EssentialsX sign type `[Trade]` (player-to-player shop with stock tracking and atomic rollback).
- Added `MIGRATION.md` covering FTB Essentials migration and FlectonePulse coexistence vs full cutover.

## 1.0.0-rc.1 - Phase 8 (Full EssentialsX Parity Release Candidate)

- Added `EssentialsPlaceholders` registering 20 non-blocking `ess` placeholders with `RareCandyAPI` `PlaceholderRegistry` (including O(1) cached `%ess_mail_unread%`).
- Added `FtbEssentialsImporter` and `/ess import ftb dryrun|apply [overwrite] [path]` using Minecraft's built-in `TagParser` SNBT parser for zero-dependency migration of warps, homes, and nicknames.
- Added silent read-only container peek (`ChestBlock.getContainer`, Barrel, Shulker Box) while vanished.
- Added supporting-block break protection for standing, wall, and ceiling-hanging registered Essentials signs.
- Added Pixelmon 9.4.4 battle-safe termination (`BattleRegistry.getBattle(Entity)` -> `endBattleWithoutXP()`) before jailing players.
- Audited `VanishService` per-viewer visibility and documented pure-server-side behavior transparently.
- Added `README.md`, `CHANGELOG.md`, updated `ROADMAP.md` (Phases 0-8 complete), and finalized `Testing.md` with `P8-01`..`P8-06` and Go/No-Go Scorecard.

## 0.7.0-alpha.1 - Phase 7 (Economy, Worth/Sell, Command Costs, 15-Type Signs)

- Added ANSI SQLite + MySQL migrations v14 (`rce_user_economy`) and v15 (`rce_signs`).
- Added `WorthConfig` (`worth.json`), `EconomyService` (delegating to `RareCandyAPI` `EconomyHelper`, async cached `/baltop`, transactional `/pay` with refund and two-step confirm, command costs), `WorthAndSellService`, `SellChestGui`, `SignLineParser`, and `EssentialsSignService` (all 15 EssentialsX sign types with waxing, anti-forgery, break/explosion protection).
- Refactored `LocaleConfig.LocaleSnapshot` from a `record` to an immutable `final class` (`276` fields preserved verbatim).

## 0.6.0-alpha.1 - Phase 6 (World, Entities, Diagnostics, Death Permissions)

- Upgraded `/fly` to NeoForge `NeoForgeMod.CREATIVE_FLIGHT` transient `AttributeModifier`, removing deprecated `mayfly` usage.
- Added `WorldTimeWeatherService` (world time/weather + personal `/ptime` & `/pweather` packets), `EntityControlService` (Pixelmon/named/tamed/display/raid-tag safe filtering, spawners, trees, ice/snow, zero-grief fun commands), `DiagnosticsAndWorldService` (`/gc`, `/itemdb`, `/worlds`, `/world`), and `DeathAndRespawnService` (`keepinv`/`keepxp`, `respawnPriority`).

## 0.5.0-alpha.1 - Phase 5 (Kits, Player Utility, Items, Portable Workstations)

- Upgraded to `RareCandyAPI 2.2.6` for 1.21.1 SNBT `ItemStack` serialization.
- Added migrations v11 (`rce_kits`), v12 (`rce_kit_claims`), and v13 (`rce_user_utility`).
- Added `KitService`, `KitListGui`, `KitPreviewGui`, `PlayerUtilityService`, `ItemUtilityService`, and `WorkstationAndMiscService` (7 portable workstations + 4-row disposal).

## 0.4.0-alpha.1 - Phase 4 (Moderation, Jails, Vanish, Staff Utilities)

- Upgraded to `RareCandyAPI 2.2.5` for `DiscordWebhookHelper`.
- Added migrations v8 (`rce_punishments`), v9 (`rce_jails`), and v10 (`rce_vanish_state`).
- Added `PunishmentService`, `JailService`, `VanishService`, and `InventoryInspectionService`.

## 0.3.0-alpha.1 - Phase 3 (Chat, Messaging, Ignore, Nicknames, AFK, Mail)

- Added migrations v5 (`rce_user_social`), v6 (`rce_ignores`), and v7 (`rce_mail`).
- Added `MessagingService`, `IgnoreService`, `NicknameService`, `AfkService`, `MailService`, and `SocialUtilityService`.

## 0.2.0-alpha.1 - Phase 2 (Teleportation, Homes, Warps, TPA, Navigation)

- Upgraded to `RareCandyAPI 2.2.4` (`TimeUtil`, `WarmupManager`, `WorldUtil.teleportSafe`).
- Added migrations v3 (`rce_homes`) and v4 (`rce_warps`).
- Added `TeleportService`, `HomeService`, `WarpService`, `TpaService`, and `NavigationService`.

## 0.1.0-alpha.1 - Phase 0 & Phase 1 (Scaffold, Core, Spawn, Info)

- Initialized standalone repository, Gradle 8.9 wrapper, ModDevGradle `2.0.78`, JUnit 5, `ROADMAP.md`, and `Testing.md`.
- Implemented `EssentialsConfig`, `LocaleConfig`, `TextFileStore`, migrations v1 (`rce_users`) and v2 (`rce_spawns`), `UserRepository`, `SpawnService`, `EssentialsPermissions`, `/ess`, `/spawn`, `/setspawn`, and info commands.
