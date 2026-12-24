# Changelog

All notable changes to `RareCandyEssentials` are documented here.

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
