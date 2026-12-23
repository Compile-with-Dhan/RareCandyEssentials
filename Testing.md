# RareCandyEssentials QA Playbook

## 1. Environment Matrix

| Field | Value |
| --- | --- |
| Mod Name | `RareCandyEssentials` (`rarecandyessentials`) |
| Mod Version | `0.1.0-alpha.1` (Phase 0 and Phase 1) |
| Platform | Pure NeoForge `21.1.248` (Minecraft `1.21.1`) |
| Required Dependencies | `RareCandyAPI >= 2.2.3`, `Pixelmon 9.4.4` |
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

## 4. Upcoming Test Sections (Pending Implementation)

### Phase 2 - Teleportation Core (Pending)
- Placeholder for `/tpa`, `/tpahere`, `/tpaccept`, `/tpdeny`, `/back`, `/top`, `/jump`, `/tppos`, `/rtp`, and warmup/cooldown tests.

### Phase 3 - Homes and Warps (Pending)
- Placeholder for `/sethome`, `/home`, `/delhome`, `/homes`, home limit scaling, `/setwarp`, `/warp`, `/delwarp`, `/warps`, and GUI browser tests.

### Phase 4 - Chat, Messaging, Mail, and AFK (Pending)
- Placeholder for `/msg`, `/r`, `/ignore`, `/socialspy`, `/nick`, `/broadcast`, `/mail`, and `/afk` tests.

### Phase 5 - Moderation and Administration (Pending)
- Placeholder for `/kick`, `/ban`, `/tempban`, `/mute`, `/warn`, `/vanish`, `/invsee`, `/enderchest`, `/freeze`, `/whois`, `/seen`, and `/sudo` tests.

### Phase 6 - Kits and Player Utilities (Pending)
- Placeholder for `/kit`, `/createkit`, `/heal`, `/feed`, `/fly`, `/speed`, `/god`, `/repair`, `/trash`, workstation commands, and info utilities tests.

### Phase 7 - World Management and Economy Parity (Pending)
- Placeholder for `/time`, `/weather`, `/ptime`, `/pweather`, `/butcher`, `/gc`, `/bal`, `/pay`, `/baltop`, `/worth`, and `/sell` tests.

### Phase 8 - Signs, Powertools, Jails, and Final Polish (Pending)
- Placeholder for sign actions, `/jail`, `/powertool`, EssentialsX importer, and full MySQL/LuckPerms regression tests.
