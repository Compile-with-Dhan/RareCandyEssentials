# RareCandyEssentials Master Roadmap

Server-side EssentialsX-parity utility mod for Minecraft 1.21.1, NeoForge 21.1.248, Pixelmon 9.4.4, and Java 21, built on `RareCandyAPI >= 2.2.3`.

Mod ID: `rarecandyessentials`
Base package: `com.rarecandy.essentials`
Current phase: Full EssentialsX Parity Achieved - Phases 0-8 Complete (`1.0.0-rc.1`)

## 1. Coexistence Boundaries

| External Mod | Overlap Area | RareCandyEssentials Strategy |
| --- | --- | --- |
| `RareCandyEcoBridge` (`rc_ecobridge`) | `/eco`, `/ecobridge`, Pixelmon-Impactor currency bridge | `respectEcoBridge: true` and `enableRootEcoCommands: false` by default so `/eco` and `/ecobridge` stay owned by `RareCandyEcoBridge`. Phase 7 economy commands delegate to `RareCandyAPI` `EconomyHelper`. |
| `FlectonePulse` | Chat formatting, join/quit broadcasts, AFK, nicknames | Toggleable `chat` and `afk` modules default off until configured. When migrating off `FlectonePulse`, enable `chat` and `afk` after disabling overlapping handlers. |
| `FTB Essentials` | `/spawn`, `/home`, `/warp`, `/tpa`, `/back`, `/rtp`, moderation, utilities | Phases 1-6 replace `FTB Essentials` command by command using SQLite/MySQL via `RareCandyAPI` `DatabaseManager` and LuckPerms-compatible permissions via `PermissionHelper`. |
| `RareCandyAPI` | Database pool, JSON config, permissions, commands, colors, scheduler, optional mod checks | Zero duplicate JDBC, HikariCP, or SLF4J jars in `META-INF/jarjar/`. All shared runtime drivers remain owned by `RareCandyAPI`. |

## 2. Phase Overview

### Phase 0 - Project Scaffold and Governance (Complete)

- Independent Git repository inside `RareCandyEssentials/` only.
- Gradle 8.9 wrapper, ModDevGradle `2.0.78`, Java 21, NeoForge `21.1.248`, Pixelmon `9.4.4`, `RareCandyAPI 2.2.3` via `mavenLocal()`.
- `META-INF/neoforge.mods.toml` with required `rarecandyapi` and `pixelmon` dependencies matching the published POM.
- `ROADMAP.md` and `Testing.md` QA playbook.
- Headless JUnit 5 test setup with `neoForge.addModdingDependenciesTo(sourceSets.test)`.
- Proposed `RareCandyAPI` additions: None required.

### Phase 1 - Core Foundation, Spawn, First-Join, Info (Complete)

- Lifecycle wiring in `RareCandyEssentialsMod` with `EventPriority.HIGH` shutdown flush before `RareCandyAPI` closes `DatabaseManager`.
- Immutable `AtomicReference` config (`config/rarecandyessentials/config.json`) and locale (`config/rarecandyessentials/messages.json`) with corrupt backups (`*-corrupt-<epoch>.json`) and automatic default regeneration.
- `TextFileStore` for `motd.txt`, `rules.txt`, `info.txt`, and `customtext/` pages with `{player}`, `{online}`, `{max_players}`, `{world}` placeholders via `ColorUtils`.
- `EssentialsDatabase` managing ANSI SQL tables `rce_users` and `rce_spawns` on both SQLite and MySQL.
- `UserData` and `UserRepository` with async login load, `ConcurrentHashMap` cache, dirty-tracked periodic/quit/shutdown flush, playtime tracking, and strict DB-error-safe first-join detection.
- `SpawnService` with `default` and per-group spawns resolved via `PermissionHelper.getPrimaryGroup`.
- `EssentialsPermissions` using OP 0 for player nodes and OP 2 for admin nodes.
- Commands: `/essentials` (`/ess`) `info`, `reload`, `module list|enable|disable`, `debug on|off`; `/setspawn [group]`, `/spawn [player] [group]`; `/motd`, `/rules`, `/info`, `/ehelp [page]`.
- Proposed `RareCandyAPI` additions: None required (reused `DatabaseManager`, `JsonConfigHelper`, `PermissionHelper`, `CommandHelper`, `ColorUtils`, `MessageUtil`, `TextBuilder`, `Scheduler`, `OptionalMods`, `WorldUtil`, `PlayerUtil`).

### Phase 2 - Teleportation Core, Homes, Warps, and Navigation (Complete)

- Built on `RareCandyAPI 2.2.4` (`TimeUtil`, `WarmupManager`, `WorldUtil` safe teleport & Nether ceiling helpers, `OptionalMods.isPixelmonPresent()`).
- ANSI SQL tables `rce_homes` and `rce_warps` (migrations v3 and v4), plus `rce_users` last-location `/back` persistence.
- Services: `TeleportService` (battle guard, cooldowns, warmups, safe landing, `/back` on teleport & death), `HomeService` (regex validation, permission-scaled limits, online/offline `player:home`), `WarpService` (optional per-warp permissions), `TpaService` (clickable `TextBuilder` buttons, expiry, `tptoggle`, `tpauto`), and `NavigationService` (`/top`, `/jump`, `/thru`, `/ascend`, `/descend` respecting Nether ceiling).
- Commands: `/sethome`, `/home`, `/delhome`, `/homes`, `/setwarp`, `/warp`, `/delwarp`, `/warps`, `/back`, `/tpa`, `/tpahere`, `/tpaccept`, `/tpdeny`, `/tpcancel`, `/tptoggle`, `/tpauto`, `/etp` (optional `/tp` via `overrideVanillaTp`), `/tpo`, `/tphere`, `/tpohere`, `/tppos`, `/tpall`, `/top`, `/jump` (`/j`), `/thru`, `/ascend` (`/asc`), `/descend` (`/desc`).
- Remaining `/rtp` deferred to a later world/navigation pass if requested.

### Phase 3 - Chat, Messaging, Mail, AFK, and Social Utilities (Complete)

- Built on `RareCandyAPI 2.2.4` (no API bump required; reused `ColorUtils.stripColors`, `TextBuilder`, `TimeUtil`, `EconomyHelper.getBalanceDecimal`, `PermissionHelper`, `MessageUtil`).
- ANSI SQL migrations v5 (`rce_user_social`), v6 (`rce_ignores`), and v7 (`rce_mail`, dialect-safe index).
- Services: `MessagingService`, `IgnoreService` (integrated with messaging, TPA, and optional chat formatting), `NicknameService` (display/tab formatting + impersonation/blacklist/perm stripping), `AfkService` (20-tick sweep, vanish-checker hook for Phase 4), `MailService` (offline send, inbox cap, clickable join notice, `sendall`), and `SocialUtilityService`.
- Commands: `/emsg` (`/etell`, `/ewhisper`, optional `/msg`/`/m`/`/w`/`/tell`), `/r` (`/reply`), `/msgtoggle`, `/ignore`, `/socialspy`, `/nick`, `/realname`, `/afk`, `/mail send|read|clear|sendall`, `/broadcast` (`/bc`), `/broadcastworld`, `/eme` (optional `/me`), `/helpop` (`/ac`), `/seen`, `/list`, `/whois`, `/ping`, `/near`, `/suicide`.
- Safe defaults: `enableChatFormatting=false`, `overrideVanillaMessaging=false`, `overrideVanillaMe=false` for clean coexistence with `FlectonePulse` and vanilla selectors.

### Phase 4 - Moderation, Punishments, Jails, Vanish, and Staff Utilities (Complete)

- Built on `RareCandyAPI 2.2.5` (`DiscordWebhookHelper` + fixed empty catch in `RareCandyMod`).
- ANSI SQL migrations v8 (`rce_punishments`), v9 (`rce_jails`), and v10 (`rce_vanish_state`).
- Services: `PunishmentService` (bans/tempbans/IP-bans synced to vanilla ban lists + login check, O(1) mute cache with namespace stripping, `/history`, optional HTTPS Discord embed webhook), `JailService` (timed jails, pre-jail return location, escape pullback, protections), `VanishService` (pure server-side tablist/entity hiding wired into Phase 3 `/list`, `/near`, `/seen`, `/emsg`, `/tpa`, AFK broadcasts, mob aggro, pickup blocking, relog persistence), and `InventoryInspectionService` (read-only/live `/invsee`, `/enderchest`, `/clearinventory`, `/sudo`).
- Commands: `/eban`, `/tempban`, `/etempban`, `/eunban`, `/ebanip`, `/eunbanip`, `/ekick`, `/kickall`, `/mute`, `/unmute`, `/history`, `/setjail`, `/deljail`, `/jails`, `/jail`, `/unjail`, `/vanish` (`/v`), `/invsee`, `/enderchest` (`/ec`), `/clearinventory` (`/ci`), `/sudo` (vanilla root commands preserved unless `overrideVanillaModeration=true`).

### Phase 5 - Kits, Player Utility, Items, and Portable Workstations (Complete)

- Built on `RareCandyAPI 2.2.6` (1.21.1 `HolderLookup.Provider`-safe SNBT `ItemStack` helpers in `ItemUtil`).
- ANSI SQL migrations v11 (`rce_kits`), v12 (`rce_kit_claims`), and v13 (`rce_user_utility`).
- Services & UI: `KitService`, `KitListGui` (`PageableGui`), `KitPreviewGui` (read-only `RareCandyGui`), `PlayerUtilityService` (persistent god/fly/speed/powertools + cooldowns), `ItemUtilityService` (`repair`, `hat`, `rename`, `lore`, `enchant`, `give`/`item`, `more`, `skull`, `condense` with custom-component protection, `book`), and `WorkstationAndMiscService` (7 portable workstations + `disposal`, `break`, `compass`, `depth`, `getpos`, `recipe`, `powertool`, `unlimited`).
- Commands: `/kit`, `/kits`, `/createkit`, `/delkit`, `/heal`, `/feed`, `/fly`, `/god`, `/speed`, `/egamemode` (`/gms`, `/gmc`, `/gma`, `/gmsp`), `/ext`, `/burn`, `/eexp`, `/rest`, `/repair`, `/hat`, `/rename`, `/lore`, `/eenchant`, `/egive`, `/item` (`/i`), `/more`, `/skull`, `/condense`, `/book`, `/workbench` (`/wb`, `/craft`), `/anvil`, `/cartography`, `/grindstone`, `/loom`, `/smithingtable`, `/stonecutter`, `/disposal` (`/trash`), `/break`, `/compass`, `/depth`, `/getpos`, `/recipe`, `/powertool` (`/pt`), `/powertooltoggle` (`/pttoggle`), `/unlimited` (vanilla roots preserved unless `overrideVanillaUtility=true`).

### Phase 6 - World Management, Entity Control, Diagnostics, and Death Permissions (Complete)

- Built on `RareCandyAPI 2.2.6` (no API bump required).
- Hardened Phase 5 `/fly` to use NeoForge `NeoForgeMod.CREATIVE_FLIGHT` transient `AttributeModifier` (`rarecandyessentials:fly_command`), removing deprecated `mayfly` usage.
- Services: `WorldTimeWeatherService` (world time/weather + `/ptime` relative/`@fixed` & `/pweather` personal packet overrides with 20-tick resync), `EntityControlService` (Pixelmon/named/tamed/leashed/display/hologram/raid-tag safe filtering, spawners, trees, ice/snow, zero-grief fun projectiles), `DiagnosticsAndWorldService` (`/gc`, `/itemdb`, `/worlds`, `/world` incl. `pixelmon:ultra_space`), and `DeathAndRespawnService` (`keepinv`/`keepxp` snapshots with consume-once restoration + `respawnPriority`).
- Commands: `/etime`, `/day`, `/night`, `/eweather`, `/sun`, `/rain`, `/thunder`, `/ptime`, `/pweather`, `/ekill`, `/killall`, `/butcher`, `/remove`, `/spawnmob`, `/lightning` (`/smite`, `/thor`), `/fireball`, `/nuke`, `/antioch`, `/kittycannon`, `/beezooka`, `/spawner`, `/tree`, `/bigtree`, `/ice`, `/snow`, `/gc` (`/lag`, `/mem`), `/itemdb`, `/worlds`, `/world` (vanilla roots preserved unless `overrideVanillaWorld=true`).

### Phase 7 - Economy Player Suite, Worth/Sell, Command Costs, and 15-Type Signs (Complete)

- Built on `RareCandyAPI 2.2.6` (no API bump required; offline UUID `EconomyHelper` methods already present).
- ANSI SQL migrations v14 (`rce_user_economy`) and v15 (`rce_signs`).
- `WorthConfig` (`config/rarecandyessentials/worth.json`) with corrupt backups and live `/setworth` edits.
- Services & UI: `EconomyService` (strictly delegates to `EconomyHelper`, async cached `/baltop`, transactional `/pay` with refund & two-step confirm, command costs), `WorthAndSellService` (custom-component protection), `SellChestGui` (4-row sell-on-close returning unsellable items cleanly), `SignLineParser` (15 types), and `EssentialsSignService` (pure server-side waxing, anti-forgery, break/explosion protection).
- Commands: `/balance` (`/bal`, `/money`), `/balancetop` (`/baltop`), `/pay`, `/paytoggle`, `/payconfirmtoggle`, `/worth`, `/setworth`, `/sell`, `/sellgui` (`respectEcoBridge=true`, `/eco` remains owned by `RareCandyEcoBridge`).

### Phase 8 - Placeholders, FTB Importer, Hardening, and 1.0.0-rc.1 (Complete)

- `EssentialsPlaceholders` registered under prefix `ess` in `RareCandyAPI` `PlaceholderRegistry` (20 non-blocking placeholders, O(1) cached `%ess_mail_unread%`).
- `FtbEssentialsImporter` (`/ess import ftb dryrun|apply [overwrite] [path]`) using built-in `TagParser` SNBT parser for warps, homes, and nicknames with per-file error isolation.
- Silent read-only container peek while vanished (`ChestBlock.getContainer`, Barrel, Shulker Box).
- Registered Essentials Sign supporting-block break protection (standing, wall, ceiling-hanging).
- Pixelmon 9.4.4 battle-safe jailing (`BattleRegistry.getBattle(Entity)` -> `endBattleWithoutXP()`).
- Complete `README.md`, `CHANGELOG.md`, `Testing.md` (`P8-01`..`P8-06` + Final Go/No-Go Scorecard).

### Post-EssentialsX Future Phases (Phase 9+ - Planned)

- `/rtp` (safe biome-aware random teleport with chunk pre-check and cooldowns).
- Optional GUI browsers for homes, warps, and online player moderation.
- Pixelmon-specific extensions (battle-safe reminders, PokeCenter quick-heal hooks, raid/gym integration presets).
- Full v1.0.0 promotion after live QA scorecard sign-off.

## 3. Non-Negotiable Engineering Rules

- Zero inline comments in any code, config, Gradle, TOML, or snippet.
- Pure ASCII only (no emojis, smart quotes, em dashes, or section signs).
- Pure server-side only (zero `net.minecraft.client.*`, `@OnlyIn`, `DistExecutor`, `Minecraft.getInstance`).
- Zero empty catch blocks; log unexpected errors via SLF4J.
- Zero duplicate `HikariCP`, `sqlite-jdbc`, `mysql-connector-j`, or `org.slf4j` jars in `META-INF/jarjar/`.
- Bytecode-verify all hooks, events, and commands with `javap -p -c` before writing integration code.
