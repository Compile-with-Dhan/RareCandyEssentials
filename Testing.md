# RareCandyEssentials QA Playbook

## 1. Environment Matrix

| Field | Value |
| --- | --- |
| Mod Name | `RareCandyEssentials` (`rarecandyessentials`) |
| Mod Version | `0.4.0-alpha.1` (Phase 0, Phase 1, Phase 2, Phase 3, and Phase 4) |
| Platform | Pure NeoForge `21.1.248` (Minecraft `1.21.1`) |
| Required Dependencies | `RareCandyAPI >= 2.2.5`, `Pixelmon 9.4.4` |
| Java Runtime | Java 21 |
| Database Modes | SQLite (default via `RareCandyAPI`) and MySQL |
| Test Accounts | 1 OP account (level 4), 1 non-OP account (level 0), 1 dedicated server console |
| Safety Reminder | Always back up `world/` and `config/rarecandyessentials/` before running corrupt-config or respawn tests on a live server. |

## 2. Phase 0 - Build, JarJar, Purity, and API Compatibility

- [ ] **P0-01 Clean Gradle build and unit tests**
  - Setup: Fresh checkout of `RareCandyEssentials/` with `RareCandyAPI 2.2.3` published in `mavenLocal()`.
  - How to Test: Run `.\gradlew.bat clean build test --rerun-tasks --console=plain --no-daemon`.
  - Expected Pass: Exit code `0`, zero compiler warnings under `-Xlint:all,-processing`, all JUnit 5 tests pass.
  - Fail Trigger: Any compilation error, warning, failed test, or missing dependency error.

- [ ] **P0-02 Jar-in-Jar hygiene**
  - Setup: Built jar exists at `build/libs/RareCandyEssentials-NeoForge-1.21.1-0.1.0-alpha.1.jar`.
  - How to Test: List archive entries under `META-INF/jarjar/`.
  - Expected Pass: Zero `HikariCP`, zero `sqlite-jdbc`, zero `mysql-connector-j`, and zero `org.slf4j` jars embedded.
  - Fail Trigger: Any JDBC, HikariCP, or SLF4J jar found inside `META-INF/jarjar/`.

- [ ] **P0-03 Server-side client purity and static hygiene**
  - Setup: Repository source and docs ready.
  - How to Test: Scan `build.gradle`, `settings.gradle`, `gradle.properties`, `src/main/**`, `src/test/**`, `ROADMAP.md`, and `Testing.md`.
  - Expected Pass: Zero client-only imports (`net.minecraft.client`, `Minecraft.getInstance`, `@OnlyIn`, `DistExecutor`), zero inline comments, zero non-ASCII/emoji/section-sign characters, zero empty catch blocks.
  - Fail Trigger: Any match reported in the scan.

- [ ] **P0-04 Git isolation**
  - Setup: `RareCandyEssentials/` initialized under `Mods/RareCandyMods/`.
  - How to Test: Verify `.git/` exists inside `RareCandyEssentials/` and does NOT exist inside `Mods/RareCandyMods/`.
  - Expected Pass: Only sibling mod folders have `.git/`; root `RareCandyMods/` is not a Git repository.
  - Fail Trigger: Missing `RareCandyEssentials/.git` or unexpected `RareCandyMods/.git`.

- [ ] **P0-05 RareCandyAPI metadata match**
  - Setup: Inspect `src/main/resources/META-INF/neoforge.mods.toml` alongside `rarecandyapi-2.2.3.pom`.
  - How to Test: Compare required dependencies and ordering.
  - Expected Pass: `rarecandyapi` (`[2.2.3,)`, `AFTER`) and `pixelmon` (`[9.4.4,)`, `AFTER`) are required.
  - Fail Trigger: Missing required dependency or mismatched version range.

## 3. Phase 1 - Core Foundation, Spawn, First-Join, and Info

- [ ] **P1-01 Clean server boot and default file generation**
  - Setup: Place `RareCandyEssentials-NeoForge-1.21.1-0.1.0-alpha.1.jar`, `RareCandyAPI 2.2.3`, and `Pixelmon 9.4.4` in `mods/`. Delete `config/rarecandyessentials/` if present.
  - How to Test: Start the dedicated server and inspect `config/rarecandyessentials/` and server logs.
  - Expected Pass: Server starts cleanly with zero errors and creates `config.json`, `messages.json`, `motd.txt`, `rules.txt`, `info.txt`, and `customtext/`.
  - Fail Trigger: Startup exception, missing default file, or section-sign formatting garbage.

- [ ] **P1-02 Database table creation (SQLite and MySQL)**
  - Setup: Dedicated server configured for SQLite (repeat once with MySQL).
  - How to Test: Start server and inspect database tables.
  - Expected Pass: Both `rce_users` and `rce_spawns` exist, and `__rarecandy_migrations` records `rarecandyessentials` v1 and v2.
  - Fail Trigger: Missing table, SQL syntax error, or migration failure log.

- [ ] **P1-03 Admin info diagnostics (OP and Console)**
  - Setup: Server running with OP account online.
  - How to Test: Run `/ess info` from both OP player and server console.
  - Expected Pass: Displays mod version, `RareCandyAPI` version/status, DB backend (`SQLite` or `MySQL`), loaded user count, active modules, and optional mod flags (`EcoBridge`, `LuckPerms`, `Pixelmon`).
  - Fail Trigger: Crash, missing console output, or incorrect DB/module state.

- [ ] **P1-04 Hot reload of config, locale, text files, and spawns**
  - Setup: Server running. Edit `motd.txt`, `rules.txt`, and a message in `messages.json`.
  - How to Test: Run `/ess reload`, then run `/motd` and `/rules`.
  - Expected Pass: Reload succeeds with zero errors; updated text appears immediately without server restart.
  - Fail Trigger: Old text remains, reload crashes, or malformed edit wipes unrelated data.

- [ ] **P1-05 Module list and toggle persistence**
  - Setup: Server running.
  - How to Test: Run `/ess module list`, `/ess module disable info`, inspect `config/rarecandyessentials/config.json`, then restart server and run `/motd` and `/ess module enable info`.
  - Expected Pass: Toggle persists in `config.json`, `/ess` clearly notes restart/command sync requirement, and after restart `/motd` is unregistered while disabled.
  - Fail Trigger: Toggle does not persist or `/ess` throws an exception on unknown module name.

- [ ] **P1-06 Debug toggle**
  - Setup: Server running.
  - How to Test: Run `/ess debug on`, trigger `/ess reload`, then `/ess debug off`.
  - Expected Pass: Debug state toggles cleanly and verbose debug log entries appear only while enabled.
  - Fail Trigger: Invalid argument error or debug logs continue after turning off.

- [ ] **P1-07 SetSpawn, Spawn, and Group Spawn**
  - Setup: OP account and non-OP account online.
  - How to Test: Run `/setspawn` at location A (overworld), `/setspawn vip` at location B (Nether or End), then run `/spawn` as non-OP, `/spawn <nonOp> default` from console, and `/spawn <nonOp> vip` as OP.
  - Expected Pass: Exact coordinates, yaw, pitch, and dimension are stored in `rce_spawns` and teleport accurately across dimensions.
  - Fail Trigger: Wrong yaw/pitch/dimension, console crash, or missing persistence after restart.

- [ ] **P1-08 First-join welcome broadcast and first-join spawn**
  - Setup: Fresh test player UUID with no row in `rce_users`, `default` spawn set, `teleportToSpawnOnFirstJoin: true`, `announceFirstJoin: true`.
  - How to Test: Join with the fresh player, disconnect, move away from spawn after rejoining once, and rejoin a second time.
  - Expected Pass: First join broadcasts welcome message and teleports to spawn; second join does NOT re-broadcast first-join or force-teleport to spawn.
  - Fail Trigger: First-join triggers repeatedly or triggers during a simulated DB error.

- [ ] **P1-09 Respawn at spawn vs End portal return**
  - Setup: `respawnAtSpawn: true` and `default` spawn set.
  - How to Test: Die as non-OP player and respawn; separately return through the End exit portal if available.
  - Expected Pass: Death respawn sends player to spawn; End portal return (`isEndConquered() == true`) is NOT overridden.
  - Fail Trigger: End portal return hijacked to spawn or death respawn ignores configured spawn.

- [ ] **P1-10 MOTD, Rules, Info, CustomText, and Help pagination**
  - Setup: Default generated `motd.txt`, `rules.txt`, `info.txt`, and at least 1 custom text file in `config/rarecandyessentials/customtext/`.
  - How to Test: Run `/motd`, `/rules`, `/info`, `/ehelp 1`, `/ehelp 2`, and verify join MOTD display.
  - Expected Pass: Placeholders (`{player}`, `{online}`, `{max_players}`, `{world}`) resolve cleanly with hex/legacy colors; `/ehelp` paginates using `helpLinesPerPage` and hides admin commands from non-OP players.
  - Fail Trigger: Unresolved literal placeholders, out-of-bounds page crash, or admin commands leaked to non-OP players.

- [ ] **P1-11 Corrupt JSON backup recovery**
  - Setup: Stop server or prepare live reload test. Overwrite `config/rarecandyessentials/config.json` and `messages.json` with `{invalid`.
  - How to Test: Run `/ess reload` or restart server.
  - Expected Pass: Corrupt files are backed up as `config-corrupt-<epoch>.json` and `messages-corrupt-<epoch>.json`; clean default files regenerate and server stays online.
  - Fail Trigger: Crash, silent overwrite without backup, or null pointer error.

- [ ] **P1-12 Non-OP permission matrix and EcoBridge coexistence**
  - Setup: Non-OP account (no LuckPerms admin nodes) and `RareCandyEcoBridge` installed.
  - How to Test: As non-OP, run `/spawn`, `/motd`, `/rules`, `/info`, `/ehelp` (allowed) and `/ess info`, `/ess reload`, `/setspawn`, `/spawn <other>` (denied). Also verify `/eco` belongs to `RareCandyEcoBridge`.
  - Expected Pass: Exact OP 0 vs OP 2 split respected; zero command collision with `/eco` or `/ecobridge`.
  - Fail Trigger: Non-OP executes admin command, player denied base command, or `/eco` overwritten.

- [ ] **P1-13 Graceful shutdown and playtime persistence**
  - Setup: Player online for at least 60 seconds.
  - How to Test: Disconnect player (and repeat with direct server `stop` while player is online), inspect `rce_users`.
  - Expected Pass: `last_quit_ms`, `logout_*` coordinates, and accumulated `playtime_ms` persist cleanly with zero SQLite lock or closed-pool errors during shutdown.
  - Fail Trigger: `Pool is closed` / `SQLITE_BUSY` errors or lost playtime/logout coordinates.

## 4. Phase 2 - Teleportation Core, Homes, Warps, and Navigation

- [ ] **P2-01 Warmup movement tolerance, move cancel, and damage cancel**
  - Setup: Non-OP player, `teleportWarmupSeconds: 3`, `cancelWarmupOnMove: true`, `cancelWarmupOnDamage: true`, `warmupMoveThresholdBlocks: 0.35`.
  - How to Test: Run `/spawn`, rotate camera/yaw/pitch without walking (test A); run `/spawn` and walk 1 block (test B); run `/spawn` and take melee/fall damage (test C).
  - Expected Pass: Camera rotation completes the teleport; walking cancels with move notice; real damage cancels with damage notice.
  - Fail Trigger: Turning camera cancels teleport, or player teleports after moving/taking damage.

- [ ] **P2-02 Cooldown and bypass permissions**
  - Setup: Non-OP player (`teleportCooldownSeconds: 5`) and OP/bypass player with `rarecandyessentials.teleport.cooldown.bypass` and `rarecandyessentials.teleport.warmup.bypass`.
  - How to Test: Non-OP runs `/home` twice back-to-back; OP runs `/home` twice back-to-back.
  - Expected Pass: Non-OP sees formatted remaining cooldown; OP teleports immediately with zero warmup or cooldown.
  - Fail Trigger: Non-OP ignores cooldown or OP is blocked.

- [ ] **P2-03 Pixelmon battle-block protection**
  - Setup: Pixelmon loaded, `blockTeleportInBattle: true`, non-OP player inside a wild/trainer battle.
  - How to Test: Attempt `/spawn`, `/home`, or `/warp`; repeat with `rarecandyessentials.teleport.inbattle.bypass`.
  - Expected Pass: Non-OP teleport is blocked with battle notice; bypass player succeeds.
  - Fail Trigger: Player escapes an active battle without bypass permission.

- [ ] **P2-04 Homes CRUD, multi-home limits, and admin player:home**
  - Setup: Non-OP with `defaultMaxHomes: 3`; second account with `rarecandyessentials.sethome.multiple.5`; OP with `rarecandyessentials.home.others` / `delhome.others` / `homes.others`.
  - How to Test: Create 3 homes (`home`, `farm`, `mine`), attempt a 4th (blocked), test `/homes`, `/home farm`, `/delhome mine`, and as OP test `/homes <nonOp>`, `/home <nonOp>:farm`, `/delhome <nonOp>:farm` (including after `<nonOp>` logs out).
  - Expected Pass: Rows persist in `rce_homes`, limit enforces per tier, admin cross-player lookup works online and offline.
  - Fail Trigger: Limit bypassed, invalid names accepted, or offline `player:home` fails.

- [ ] **P2-05 Warps CRUD and per-warp permissions**
  - Setup: OP and non-OP accounts. Set `perWarpPermission: true` and run `/ess reload`.
  - How to Test: OP runs `/setwarp market` and `/setwarp staff`; non-OP runs `/warps` and tries `/warp staff`; grant `rarecandyessentials.warps.staff` and retry; test `/warp market <nonOp>` from console.
  - Expected Pass: `rce_warps` persists across restarts; non-OP only sees and accesses permitted warps; console `/warp <name> <player>` succeeds instantly.
  - Fail Trigger: Non-OP accesses restricted warp or console warp throws exception.

- [ ] **P2-06 /back on teleport and death**
  - Setup: `saveBackOnTeleport: true`, `saveBackOnDeath: true`.
  - How to Test: Teleport from location A to `/spawn`, run `/back`; then die at location B, respawn, and run `/back`.
  - Expected Pass: First `/back` returns to A; death prompt appears and second `/back` returns to B.
  - Fail Trigger: `/back` is empty after teleport or death, or lands in lava/void.

- [ ] **P2-07 TPA clickable buttons, /tpahere, /tptoggle, /tpauto, and expiry**
  - Setup: Two non-OP accounts (A and B) and `tpaExpireSeconds: 15`.
  - How to Test: A runs `/tpa B` -> B clicks `[Accept]`; test `/tpahere` + `[Deny]`; test `/tpcancel`; test waiting 16s for expiry; B runs `/tptoggle` (A blocked); B toggles off and runs `/tpauto` (instant request).
  - Expected Pass: Clickable `[Accept]`/`[Deny]` execute `/tpaccept <sender>` and `/tpdeny <sender>`; toggles and expiry behave accurately; logout cleans pending requests.
  - Fail Trigger: Self-request succeeds, expired request accepted, or clickable buttons broken.

- [ ] **P2-08 Admin TP suite and vanilla /tp safety**
  - Setup: `overrideVanillaTp: false` by default.
  - How to Test: Verify vanilla `/tp` still accepts selectors (`@p`), then run `/etp`, `/tpo`, `/tphere`, `/tpohere`, `/tppos <x> <y> <z> [yaw] [pitch] [world]`, and `/tpall`.
  - Expected Pass: Instant teleports succeed across dimensions with zero warmup; vanilla `/tp` unaffected while `overrideVanillaTp: false`.
  - Fail Trigger: Vanilla `/tp` overridden unexpectedly or `/tppos` fails on dimension ID.

- [ ] **P2-09 Navigation commands and Nether ceiling safety**
  - Setup: OP player in overworld cave, facing a 2-block wall, and inside the Nether.
  - How to Test: Run `/top`, `/jump` (`/j`), `/thru`, `/ascend 1` (`/asc`), `/descend 1` (`/desc`). Repeat `/top` and `/ascend` inside the Nether.
  - Expected Pass: Player lands safely on solid floors with 2-high passable clearance and NEVER lands above the Nether bedrock ceiling (`Y <= 126`).
  - Fail Trigger: Player suffocates in wall/bedrock or lands on Nether roof at `Y >= 127`.

## 5. Phase 3 - Chat, Messaging, Ignore, Nicknames, AFK, Mail, and Social Utilities

- [ ] **P3-01 Private messaging, reply, and msgtoggle**
  - Setup: Two non-OP accounts (A and B) plus server console.
  - How to Test: A runs `/emsg B hello`, B runs `/r hi`, console runs `/emsg A notice`; B runs `/msgtoggle`, A retries `/emsg B blocked`; OP retries `/emsg B staff`.
  - Expected Pass: Messages deliver cleanly, `/r` tracks last partner, `/msgtoggle` blocks non-bypass players and persists across restart, console can message players.
  - Fail Trigger: Reply goes to wrong player, toggle fails to persist, or console throws exception.

- [ ] **P3-02 Ignore list and exempt rules**
  - Setup: Accounts A and B (non-OP) and OP account (with `rarecandyessentials.ignore.exempt`).
  - How to Test: A runs `/ignore B`; B tries `/emsg A hi`, `/tpa A`, and `/mail send A hi`; A runs `/ignore list` and `/ignore B` to unignore; A tries `/ignore <OP>`.
  - Expected Pass: Ignored player is blocked from messaging, TPA, and mail; unignore restores access; exempt staff cannot be ignored; rows persist in `rce_ignores`.
  - Fail Trigger: Ignored player bypasses `/tpa` or `/mail`, or self-ignore succeeds.

- [ ] **P3-03 SocialSpy visibility**
  - Setup: Staff account with `rarecandyessentials.socialspy`, plus A and B.
  - How to Test: Staff runs `/socialspy`; A runs `/emsg B secret`; staff runs `/emsg A test`.
  - Expected Pass: Staff sees A -> B spy line without seeing their own message duplicated; toggling `/socialspy` off stops spy lines.
  - Fail Trigger: Non-OP reads spy lines or staff receives duplicate lines for own messages.

- [ ] **P3-04 Nicknames, formatting perms, blacklist, impersonation, and /realname**
  - Setup: Non-OP account (no nick color perms) and OP account (with `nick.color`/`nick.rgb`/`nick.format`).
  - How to Test: Test `/nick &aAce` with and without color perm, `/nick Admin` (blacklisted), `/nick <otherOnlinePlayer>` (impersonation), `/nick ~Custom`, `/realname cust`, `/nick off`.
  - Expected Pass: Display name and tab list name update immediately and persist in `rce_user_social`; length checked on stripped plain text; blacklist and impersonation blocked.
  - Fail Trigger: Non-OP injects hex colors without permission, or impersonates another real username.

- [ ] **P3-05 Manual/auto AFK, head-turn tolerance, and kick exemption**
  - Setup: `afkAutoSeconds: 15`, `afkAutoKickSeconds: 30` (temporary test values), non-OP and OP accounts.
  - How to Test: Run `/afk eating`, rotate camera only (stays AFK), walk 1 block (exits AFK), stand idle 15s (enters auto-AFK), stay idle 30s more (non-OP kicked, OP exempt).
  - Expected Pass: Head turns do not clear AFK; real movement/chat/non-`/afk` commands clear AFK; auto-kick respects `rarecandyessentials.afk.kickexempt`.
  - Fail Trigger: Rotating camera clears AFK, running `/afk` immediately un-AFKs, or exempt staff is kicked.

- [ ] **P3-06 Offline mail, login clickable notice, clear, and sendall**
  - Setup: Account A online, Account B offline (has row in `rce_users`).
  - How to Test: A runs `/mail send B Welcome back`; B logs in and clicks `[Click to Read Mail]`; B runs `/mail read`, `/mail clear`; OP runs `/mail sendall Event tonight`.
  - Expected Pass: Mail persists in `rce_mail`; B receives clickable unread notice on login; reading marks mail read; `clear` removes rows; `sendall` queues to all known users.
  - Fail Trigger: Unread count never clears, offline send fails, or inbox limit ignored.

- [ ] **P3-07 Broadcast, HelpOp, Seen, List, Whois, Ping, Near, and Suicide**
  - Setup: OP and non-OP accounts online in same world.
  - How to Test: Run `/bc test`, `/broadcastworld minecraft:overworld hi`, `/helpop need help`, `/seen <offlinePlayer>`, `/list`, `/whois <nonOp>`, `/ping`, `/near 200`, `/suicide`.
  - Expected Pass: All commands format cleanly; `/helpop` notifies staff + console log; `/seen` includes logout coords only for `rarecandyessentials.seen.extra`; `/whois` displays balance cleanly.
  - Fail Trigger: Null balance crash, non-OP sees admin `/seen` coords, or `/suicide` fails.

- [ ] **P3-08 FlectonePulse and vanilla command coexistence**
  - Setup: Default `enableChatFormatting: false`, `overrideVanillaMessaging: false`, `overrideVanillaMe: false`.
  - How to Test: Send normal chat, run vanilla `/msg @p test`, and run `/me waves`.
  - Expected Pass: Vanilla chat formatting and selectors remain untouched when overrides are false; `/emsg`, `/r`, and `/eme` still work.
  - Fail Trigger: Chat double-formatted or vanilla `/msg`/`/me` overridden unexpectedly.

## 6. Phase 4 - Moderation, Punishments, Jails, Vanish, and Staff Utilities

- [ ] **P4-01 Ban, TempBan, Unban, offline and console safety**
  - Setup: OP player, non-OP player (A), server console.
  - How to Test: Run `/tempban A 1m testing`, try rejoining as A, wait 1m (or run `/eunban A`), rejoin as A; repeat `/eban A` offline from console.
  - Expected Pass: Disconnect screen shows reason and remaining duration; expired tempban auto-clears and removes vanilla ban entry; console/offline bans persist in `rce_punishments`.
  - Fail Trigger: Banned player reconnects early, expired tempban stays stuck, or console throws exception.

- [ ] **P4-02 IP ban and unban**
  - Setup: Online non-OP player A and OP/console.
  - How to Test: Run `/ebanip A alt check`, attempt reconnect from A's IP, then run `/eunbanip <ip>`.
  - Expected Pass: Invalid IP syntax rejected; valid IP ban disconnects matching players and blocks reconnect; unban restores access.
  - Fail Trigger: Invalid IP accepted or unbanned IP stays blocked.

- [ ] **P4-03 Kick and KickAll with exempt protection**
  - Setup: Non-OP A, OP B (with `rarecandyessentials.kick.exempt`), console.
  - How to Test: Run `/ekick A test`, rejoin, run `/kickall maintenance`.
  - Expected Pass: Non-exempt player is kicked and recorded in `rce_punishments`; exempt staff stays online.
  - Fail Trigger: Exempt staff kicked or kick missing from `/history`.

- [ ] **P4-04 Mute, namespace bypass blocking, expiry, and Unmute**
  - Setup: Non-OP A and OP.
  - How to Test: Run `/mute A 1m spamming`; as A send chat, `/msg B hi`, `/minecraft:tell B hi`, `/r hi`, `/mail send B hi`; wait 1m or run `/unmute A`.
  - Expected Pass: Chat and muted commands (including namespaced aliases) are blocked; normal commands like `/spawn` still work; mute expires automatically.
  - Fail Trigger: Player bypasses mute via `/minecraft:tell` or mute persists after expiry.

- [ ] **P4-05 Jails, escape pullback, protections, and auto-release**
  - Setup: OP and non-OP A.
  - How to Test: Run `/setjail cell1`, `/jail A cell1 1m timeout`; as A attempt breaking blocks, placing blocks, `/home`, and walking >8 blocks away; verify `/helpop` still works; wait 1m or run `/unjail A`.
  - Expected Pass: Player is teleported to jail, blocked from break/place/teleport/disallowed commands, pulled back if escaping, damage blocked while `jailInvulnerable: true`, and restored to pre-jail location on release.
  - Fail Trigger: Jailed player escapes or destroys blocks.

- [ ] **P4-06 Pure server-side Vanish (2-account test + Phase 3 integration)**
  - Setup: Vanished OP (V), normal non-OP (N), seeing staff (S with `rarecandyessentials.vanish.see`).
  - How to Test: V runs `/vanish`; verify N cannot see V in tablist, world, `/list`, `/near`, `/seen`, `/emsg`, or `/tpa`; drop items near V and lure hostile mobs; confirm S still sees V; V relogs with `vanishPersistAcrossRelog: true`.
  - Expected Pass: Hidden from N in packets and Phase 3 commands, no item pickup or mob aggro, visible to S, persists across relog.
  - Fail Trigger: Non-seer sees V in tablist/`/list`/`/near`, mobs aggro V, or vanish lost on relog.

- [ ] **P4-07 Invsee (read-only vs modify) and EnderChest**
  - Setup: Target player A with items; viewer B (only `invsee`), viewer C (`invsee` + `invsee.modify`).
  - How to Test: B opens `/invsee A` and tries dragging/shift-clicking items; C opens `/invsee A` and moves an item; A disconnects while C has menu open; repeat for `/enderchest A`.
  - Expected Pass: B cannot steal/modify items; C edits live; menu closes cleanly when A disconnects.
  - Fail Trigger: Read-only viewer steals items or disconnect crashes/dupes.

- [ ] **P4-08 ClearInventory, Sudo, History, and optional Discord webhook**
  - Setup: OP and non-OP A; optional HTTPS Discord webhook configured.
  - How to Test: Run `/ci A minecraft:stone`, `/ci A`, `/sudo A c:hello`, `/sudo A /rules`, `/sudo <exemptOP> /rules`, and `/history A 1`. Check Discord channel if webhook enabled.
  - Expected Pass: Exact removed count reported, sudo respects `sudo.exempt`, history paginates cleanly, optional webhook posts valid HTTPS embed off-thread with zero server hitch.
  - Fail Trigger: `http://` webhook accepted, sudo hits exempt staff, or server freezes on webhook failure.

### Phase 5 - Kits, Player Utility, Items, and Portable Workstations (`0.5.0-alpha.1`)

- [ ] **P5-01 Kit Creation, SNBT Persistence, Cooldown, and One-Time Lock**
  - Setup: OP and non-OP A; hold enchanted, renamed, lore, and Pixelmon items.
  - How to Test: Run `/createkit starter 1h false`, `/createkit welcome 0 true`, restart server, run `/kit starter` twice as A, and claim `/kit welcome` twice as A.
  - Expected Pass: Items restore with exact DataComponents/enchantments/lore; second `/kit starter` shows remaining cooldown; second `/kit welcome` is blocked; kits survive restart.
  - Fail Trigger: Missing components, cooldown resets on restart, or one-time kit claimed twice.

- [ ] **P5-02 Kit Preview GUI, Browser GUI, First-Join Kit, and Full-Inventory Drop**
  - Setup: Set `firstJoinKit: "starter"` in `config.json`; fill A's inventory with cobblestone.
  - How to Test: Open `/kits` (left-click claim, right-click preview), try dragging/shift-clicking inside `/kit preview starter`, claim `/kit starter` with full inventory, and join on a fresh account.
  - Expected Pass: Read-only preview blocks theft/dupes; overflow items drop cleanly at feet; fresh account receives `firstJoinKit` once.
  - Fail Trigger: Items stolen from preview GUI or lost when inventory is full.

- [ ] **P5-03 Player Utility (`/heal`, `/feed`, `/fly`, `/god`, `/speed`, `/egamemode`, `/ext`, `/burn`, `/eexp`, `/rest`)**
  - Setup: OP and non-OP A; damage A and drain hunger.
  - How to Test: Run `/heal A`, `/feed A`, `/fly A on`, `/god A on`, `/speed walk 2`, `/speed fly 3`, `/gms`, `/gmc`, `/burn A 5`, `/ext A`, `/eexp give A 5L`, `/rest A`. Test falling/mob hits in god mode and relog to verify fly/speed persistence.
  - Expected Pass: God cancels damage and preserves hunger; speed clamps safely to `maxSpeedMultiplier`; fly/speed persist across relog and respawn.
  - Fail Trigger: Unclamped speed crashes server, god takes damage, or `/eexp` fails from console.

- [ ] **P5-04 Item Utilities (`/repair`, `/hat`, `/rename`, `/lore`, `/eenchant`, `/egive`, `/item`, `/more`, `/skull`, `/condense`, `/book`)**
  - Setup: OP holding damaged pickaxe, written book (authored by self and by another player), 20 plain iron ingots, and 9 renamed/enchanted diamonds.
  - How to Test: Run `/repair hand`, `/repair all`, `/hat` (with existing helmet equipped), `/rename &aHero Blade`, `/lore add &7Line 1`, `/eenchant efficiency 5`, `/eenchant efficiency 10` (unsafe check), `/egive A minecraft:emerald 128`, `/more`, `/skull`, `/condense all`, and `/book`.
  - Expected Pass: `/hat` swaps cleanly without losing helmet; unsafe enchant rejected when `unsafeEnchantmentsAllowed: false`; `/condense` turns 20 plain ingots into 2 blocks + 2 ingots and skips renamed/enchanted diamonds; `/book` refuses another player's book without `book.others`.
  - Fail Trigger: Helmet deleted on `/hat`, custom items condensed/destroyed, or unsafe enchant bypassed.

- [ ] **P5-05 Portable Workstations and Disposal**
  - Setup: OP/player standing far away from any placed crafting table or anvil.
  - How to Test: Open `/workbench`, `/anvil`, `/cartography`, `/grindstone`, `/loom`, `/smithingtable`, `/stonecutter`, and `/disposal`; place an item in input slot and close the menu without finishing.
  - Expected Pass: All 7 stations stay open (no instant auto-close), return leftover input items cleanly on close, and `/disposal` discards items placed inside on close.
  - Fail Trigger: Station closes immediately or deletes input items on close.

- [ ] **P5-06 Misc Utilities (`/break`, `/compass`, `/depth`, `/getpos`, `/recipe`)**
  - Setup: OP and jailed test player.
  - How to Test: Look at stone and bedrock and run `/break`; run `/compass`, `/depth`, `/getpos`, and `/recipe minecraft:chest`.
  - Expected Pass: Stone breaks, bedrock blocked without `break.bedrock`, jailed player blocked from `/break`, compass/depth/pos report accurate values, `/recipe` prints crafting ingredients.
  - Fail Trigger: Bedrock broken without perm or `/break` works while jailed.

- [ ] **P5-07 PowerTools and Unlimited Items**
  - Setup: OP holding a stick and cobblestone in Survival mode.
  - How to Test: Run `/pt compass` on stick, right-click air and block repeatedly, run `/pttoggle` and right-click again, run `/unlimited cobblestone` and place blocks.
  - Expected Pass: PowerTool runs `/compass` once per main-hand click respecting `powerToolCooldownMillis` and stops when toggled off; unlimited cobblestone replenishes stack in Survival without affecting Creative.
  - Fail Trigger: Double-firing on off-hand, permission escalation, or losing unlimited item binding.

- [ ] **P5-08 Console Safety and Coexistence Check**
  - Setup: Server console and `overrideVanillaUtility: false`.
  - How to Test: Run `/kit starter A`, `/heal A`, `/egive A minecraft:apple 16`, `/eexp give A 100`, and `/kits list` from console; verify vanilla `/give` and `/gamemode` remain vanilla.
  - Expected Pass: Console-safe commands succeed cleanly and vanilla root commands remain untouched.
  - Fail Trigger: Console crash or unexpected override of vanilla command selectors.

### Phase 6 - World Management, Entity Control, Diagnostics, and Death Permissions (`0.6.0-alpha.1`)

- [ ] **P6-01 Hardened `/fly` via `NeoForgeMod.CREATIVE_FLIGHT`**
  - Setup: Non-OP Survival player A and OP.
  - How to Test: Run `/fly A on`, change dimensions (Overworld -> Nether -> Overworld), die/respawn, and run `/fly A off`.
  - Expected Pass: Flight remains active across attribute refreshes, dimension changes, and respawns until explicitly disabled; disabling clears `rarecandyessentials:fly_command` modifier cleanly.
  - Fail Trigger: Survival flight resets on dimension change or cannot be turned off.

- [ ] **P6-02 World Time & Weather (`/etime`, `/day`, `/night`, `/eweather`, `/sun`, `/rain`, `/thunder`)**
  - Setup: OP and server console.
  - How to Test: Run `/day`, `/night`, `/etime noon minecraft:overworld`, `/rain 60`, `/thunder 60`, `/sun`; repeat from console.
  - Expected Pass: World time and weather update cleanly from both player and console; vanilla `/time` and `/weather` remain untouched when `overrideVanillaWorld: false`.
  - Fail Trigger: Invalid duration crash or console failure.

- [ ] **P6-03 Personal `/ptime` and `/pweather` Isolation (2-Account Test)**
  - Setup: Two online players A and B in Overworld during clear daytime.
  - How to Test: Run `/ptime @night A` and `/pweather rain A`; wait 5 seconds and switch dimensions; verify B still sees clear daytime; run `/ptime reset A` and `/pweather reset A`.
  - Expected Pass: Only A sees frozen night and rain across 20-tick resyncs and dimension changes; B is unaffected; reset restores real server state.
  - Fail Trigger: Personal time flickers back to server time or leaks to player B.

- [ ] **P6-04 Pixelmon & Hologram Safe `/killall`, `/butcher`, `/remove`**
  - Setup: Area containing wild Pixelmon, a raid/shrine-tagged mob, a named zombie, a tamed wolf, a `TextDisplay`/marker `ArmorStand` hologram, normal hostile mobs, and dropped items.
  - How to Test: Run `/butcher 64`, `/killall all 64`, and `/remove drops 64` as OP without `killall.pixelmon`.
  - Expected Pass: Only unprotected hostile mobs and drops are removed; Pixelmon, raid-tagged, named, tamed, and hologram entities remain untouched.
  - Fail Trigger: Wild Pixelmon, holograms, or named pets deleted by `/killall`.

- [ ] **P6-05 SpawnMob, Lightning, and Zero-Grief Fun Commands**
  - Setup: OP near fragile builds with `funCommandsBreakBlocks: false`.
  - How to Test: Run `/spawnmob zombie 3`, `/lightning`, `/fireball`, `/nuke`, `/antioch`, `/kittycannon`, and `/beezooka`.
  - Expected Pass: Mobs spawn (clamped to `maxSpawnMobCount`), explosions deal zero block damage, and launched cats/bees pop harmlessly after 20 ticks.
  - Fail Trigger: Blocks broken while `funCommandsBreakBlocks: false` or runaway invincible cats/bees left behind.

- [ ] **P6-06 Spawners, Trees, Ice, and Snow**
  - Setup: OP looking at a mob spawner, dirt/grass block, exposed water pond, and flat terrain.
  - How to Test: Run `/spawner skeleton`, `/tree oak`, `/bigtree spruce`, `/ice 6`, and `/snow 6`.
  - Expected Pass: Spawner updates immediately, trees generate on valid soil, exposed water source blocks turn to ice, and snow layers cover solid surfaces within radius.
  - Fail Trigger: Spawner fails to sync visually or radius exceeds `iceSnowMaxRadius`.

- [ ] **P6-07 Diagnostics (`/gc`), ItemDB, and World Switching (`/worlds`, `/world`)**
  - Setup: OP, console, and Pixelmon loaded.
  - How to Test: Run `/gc`, `/lag`, `/mem` from player and console; run `/itemdb` holding an enchanted item; run `/worlds` and click `[Teleport]` or `/world ultra_space`.
  - Expected Pass: `/gc` prints uptime, TPS/MSPT, JVM memory, and per-dimension chunk/entity counts; `/itemdb` prints exact ID/components; `/world ultra_space` safely teleports to `pixelmon:ultra_space`.
  - Fail Trigger: TPS > 20.0, console NPE, or unsafe spawn in Nether/Ultra Space.

- [ ] **P6-08 Permission-Based `keepinv` / `keepxp` and `respawnPriority`**
  - Setup: Set `/gamerule keepInventory false`; grant player A `rarecandyessentials.keepinv` and `rarecandyessentials.keepxp` with items in main inventory, armor, and offhand plus 15 XP levels.
  - How to Test: Kill A via `/ekill A` and respawn; repeat once without permissions; test `respawnPriority: "BED_THEN_SPAWN"` vs `"SPAWN_ALWAYS"` and verify End exit portal still returns cleanly.
  - Expected Pass: With perms, zero drops spawn on ground and exact inventory/armor/offhand/XP restore with no duplication; without perms, items drop normally; End portal bypasses spawn override.
  - Fail Trigger: Duplicated items, lost armor/offhand, or End portal stuck at spawn.

### Phase 7 - Economy Player Suite, Worth/Sell, Command Costs, and 15-Type Signs (`0.7.0-alpha.1`)

- [ ] **P7-01 RareCandyEcoBridge Coexistence**
  - Setup: Run server with `RareCandyEcoBridge 1.2.0` + `RareCandyEssentials 0.7.0-alpha.1` and default `respectEcoBridge: true`, `enableRootEcoCommands: false`.
  - How to Test: Run `/eco balance <player>` and `/ecobridge status`; run `/bal` and `/ess info`.
  - Expected Pass: `/eco` stays owned by `RareCandyEcoBridge`; `/bal` displays the exact same bridged currency balance.
  - Fail Trigger: Command conflict on `/eco` or mismatched currency balance.

- [ ] **P7-02 Balance, Baltop Async Cache, and Offline Balance**
  - Setup: Multiple known players in `rce_users` with varied balances (including zero).
  - How to Test: Run `/bal`, `/bal <offlinePlayer>` as OP, and `/baltop 1`.
  - Expected Pass: Offline balance resolves cleanly via UUID; `/baltop` runs off-thread, excludes zero balances when configured, prints total wealth + viewer rank, and caches for `baltopCacheSeconds`.
  - Fail Trigger: Main-thread stall on `/baltop` or zero balances listed when excluded.

- [ ] **P7-03 Transactional `/pay`, `/paytoggle`, `/payconfirmtoggle`, and Ignore Blocking**
  - Setup: Two players A and B (and OP).
  - How to Test: Test `/pay B 1.5k`, `/pay B -5`, `/pay A 10`, `/paytoggle` on B then `/pay B 10`, `/ignore A` on B then `/pay A->B`, `/payconfirmtoggle` on A then `/pay B 15000` twice within 30s.
  - Expected Pass: Valid shorthand payments transfer atomically with Pixelmon/Impactor sync; invalid/self/ignored/toggled payments blocked; large payments prompt once and execute on repeat.
  - Fail Trigger: Double-deduction, lost money on failed deposit, or self-pay allowed.

- [ ] **P7-04 `/setworth`, `/worth`, `/sell`, and Custom-Component Protection**
  - Setup: OP and player A holding 16 plain iron ingots plus 1 renamed/enchanted diamond.
  - How to Test: Run `/worth iron_ingot 16`, `/setworth emerald 200`, `/sell all`, and `/sell hand` on the renamed diamond.
  - Expected Pass: Plain items sell for exact `BigDecimal` payout; renamed/enchanted diamond is skipped with a protected-skipped notice; `worth.json` persists edits live.
  - Fail Trigger: Quest/custom-component items sold or worth edit lost on reload.

- [ ] **P7-05 `/sellgui` Return Safety**
  - Setup: Player A holding plain cobblestone, an unsellable stick, and a renamed iron ingot.
  - How to Test: Open `/sellgui`, place all three items inside, and close the menu.
  - Expected Pass: Plain cobblestone is sold and credited; stick and renamed iron ingot return cleanly to player's inventory (or drop if full).
  - Fail Trigger: Unsellable or protected items deleted or duplicated on close.

- [ ] **P7-06 Command Costs and Bypass Permission**
  - Setup: Set `commandCostsEnabled: true` and `commandCosts: { "heal": "500" }`; test with broke player A, wealthy player B, and OP/staff holding `commandcost.bypass`.
  - How to Test: Run `/heal` as A, B, and staff.
  - Expected Pass: A is blocked with insufficient funds; B is charged 500; staff bypasses free.
  - Fail Trigger: Charge skipped for normal player or OP blocked by cost.

- [ ] **P7-07 Essentials 15-Type Signs Activation, Waxing, Anti-Forgery, and Use**
  - Setup: OP (`signs.create.*`) and non-OP A.
  - How to Test: Place signs `[Buy]` / `16` / `diamond` / `500`, `[Sell]` / `16` / `iron_ingot` / ``, `[Kit]` / `starter`, `[Warp]` / `spawn`, `[Heal]`, `[Repair]` / `hand`, `[Disposal]`, `[Balance]`, `[Free]` / `stone`. Right-click as OP to activate; have A place an identical `[Buy]` sign and try activating it; have A use OP's activated signs.
  - Expected Pass: OP signs format Line 1 in bold dark blue, wax cleanly (`isWaxed == true`), persist across restarts in `rce_signs`, and execute actions; A cannot forge/activate unregistered signs.
  - Fail Trigger: Non-OP activates fake `[Buy]` sign or players edit activated sign text.

- [ ] **P7-08 Sign Break and Explosion Protection**
  - Setup: Activated `[Buy]` sign attached to a block; OP and non-OP A.
  - How to Test: Have A try breaking the sign; have OP try breaking without sneaking; ignite TNT next to the sign and its supporting wall block; have OP sneak-break the sign.
  - Expected Pass: Non-OP break, standing OP break (when `signRequireSneakToBreak: true`), and TNT explosions preserve the sign and wall block; sneak-break by OP removes sign from `rce_signs`.
  - Fail Trigger: TNT destroys protected sign or stale record stays in `rce_signs`.

### Phase 8 - Placeholders, FTB Importer, Hardening, and 1.0.0-rc.1 (`1.0.0-rc.1`)

- [ ] **P8-01 PlaceholderRegistry (`ess`) Integration**
  - Setup: Player A with nickname, 1 home, unread mail, balance, AFK off, vanish off.
  - How to Test: Evaluate `%ess_nick%`, `%ess_nick_stripped%`, `%ess_homes_used%`, `%ess_homes_max%`, `%ess_afk%`, `%ess_afk_tag%`, `%ess_mail_unread%`, `%ess_bal_formatted%`, `%ess_online_visible%`, and `%ess_warps_count%` via scoreboard/chat placeholder consumers.
  - Expected Pass: All placeholders resolve accurately from cached state with zero main-thread DB stalls; `%ess_online_visible%` drops when staff vanish.
  - Fail Trigger: Unresolved literal `%ess_*%`, synchronous DB query warning, or NPE on null player.

- [ ] **P8-02 FTB Essentials SNBT Importer (`dryrun` and `apply`)**
  - Setup: Backup world/DB first; place sample `ftbessentials/warps.snbt` and `ftbessentials/playerdata/<uuid>.snbt` plus one intentionally malformed `.snbt` file.
  - How to Test: Run `/ess import ftb dryrun [path]`, verify DB unchanged; run `/ess import ftb apply [path]` (skip conflicts); run `/ess import ftb apply overwrite [path]`.
  - Expected Pass: Dryrun reports exact counts without writing; malformed file logs warning and is skipped cleanly; `apply` skips conflicts unless `overwrite` is passed; warps appear live immediately.
  - Fail Trigger: One bad SNBT file aborts entire import or dryrun mutates database.

- [ ] **P8-03 Silent Read-Only Container Peek While Vanished**
  - Setup: Vanished OP (V) and observing non-OP (N) standing beside a chest, double chest, barrel, and shulker box containing diamonds.
  - How to Test: V right-clicks each container with `vanishSilentContainerPeek: true` and attempts taking, shift-clicking, and dragging items out.
  - Expected Pass: V sees snapshot contents; N sees zero lid animation and hears zero open sound; V cannot steal or duplicate items.
  - Fail Trigger: Chest animates/plays sound to N, or items move/dupe inside peek menu.

- [ ] **P8-04 Registered Sign Supporting-Block Break Protection**
  - Setup: Activated wall `[Buy]` sign mounted on stone, standing `[Warp]` sign on dirt, and ceiling-hanging `[Heal]` sign beneath oak planks; non-OP A and OP.
  - How to Test: Have A try breaking each supporting block; have OP try breaking without sneaking; have OP sneak-break supporting block.
  - Expected Pass: Unauthorized breaks and standing breaks (when `signRequireSneakToBreak: true`) are cancelled; OP sneak-break cleanly removes the sign record from `rce_signs`.
  - Fail Trigger: Supporting block broken leaving orphaned row in `rce_signs`.

- [ ] **P8-05 Pixelmon Battle-Safe `/jail`**
  - Setup: Player A engaged in an active wild Pixelmon 9.4.4 battle; OP and configured jail `cell1`.
  - How to Test: Run `/jail A cell1 1m timeout` mid-battle.
  - Expected Pass: Pixelmon battle terminates cleanly (`endBattleWithoutXP`) before teleporting A to `cell1`; no stuck client battle GUI.
  - Fail Trigger: Client stuck on battle overlay or server exception on teleport.

- [ ] **P8-06 Multi-Mod Stack Boot & 5-Minute Spark MSPT Profiling**
  - Setup: Full stack (`RareCandyAPI 2.2.6`, `RareCandyEcoBridge 1.2.0`, `UltimatePokeBuilder 1.4.0`, `RareCandyRaidBoss 3.4.0-alpha.1`, `RareCandyEssentials 1.0.0-rc.1`).
  - How to Test: Boot server cleanly, run `/spark profiler start --timeout 300`, perform normal commands/teleports/signs/AFK sweeps, review profile report and `logs/latest.log`.
  - Expected Pass: Zero duplicate driver/SLF4J warnings, zero command collisions (`/eco` owned by `RareCandyEcoBridge`), clean `EventPriority.HIGH` shutdown flush, stable MSPT under 50ms.
  - Fail Trigger: Classloading conflicts, unhandled errors, or measurable tick spikes from Essentials sweeps.

## 8. Final Pre-Deployment Go / No-Go Scorecard (`1.0.0-rc.1` -> `1.0.0`)

| Gate | Requirement | Status |
| --- | --- | --- |
| Build & Tests | `clean build test --rerun-tasks` exit `0`, zero warnings, all JUnit 5 suites passing | [ ] |
| JarJar Cleanliness | `:jarJar NO-SOURCE`, `0` embedded Hikari/SQLite/MySQL/SLF4J jars | [ ] |
| Static Hygiene | `0` non-ASCII, `0` client-only imports, `0` empty catches, `0` inline comments | [ ] |
| Suite Coexistence | `/eco` stays owned by `RareCandyEcoBridge`; `FlectonePulse` chat/AFK safe | [ ] |
| Database Safety | SQLite + MySQL migrations v1..v15 clean; clean shutdown flush | [ ] |
| Vanish & Security | Tablist/entity hiding verified; silent peek read-only; sign anti-forgery & support protection verified | [ ] |
| Pixelmon Safety | Battle guard on TP, battle-safe `/jail`, Pixelmon entities protected on `/killall` | [ ] |
| Spark Profiling | 5-minute live profile shows stable MSPT and zero Essentials hot paths | [ ] |
