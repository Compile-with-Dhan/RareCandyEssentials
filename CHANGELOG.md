# Changelog

All notable changes to `RareCandyEssentials` are documented here.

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
