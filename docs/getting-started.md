# Getting Started

`RareCandyEssentials` is a pure server-side EssentialsX-parity utility mod for Minecraft `1.21.1` on NeoForge `21.1.248`, built on `RareCandyAPI`.

## Requirements

- Minecraft: `1.21.1`
- NeoForge: `21.1.248`
- Java: `21`
- `RareCandyAPI`: `>= 2.2.6` (required; owns shared HikariCP, SQLite, and MySQL drivers)
- `Pixelmon`: `9.4.4` (required by `RareCandyAPI`)
- Optional: `LuckPerms` (permissions/groups), `Impactor` (economy), `RareCandyEcoBridge` (`/eco` bridge)

## Installation

1. Install `RareCandy API-Neoforge-1.21.1-2.2.6.jar` in your server's `mods/` folder.
2. Install `RareCandyEssentials-NeoForge-1.21.1-1.2.0-rc.4.jar` in `mods/`.
3. Start the server once to generate the folder-separated TOML layout under `config/rarecandyessentials/`.

`RareCandyEssentials` bundles zero embedded `META-INF/jarjar/` dependencies and uses NeoForge's built-in NightConfig TOML parser.

## Directory Layout

```text
config/rarecandyessentials/
  config/
    core.toml
    gameplay.toml
    social.toml
    economy.toml
    discord.toml
    kits.toml
    custom_commands.toml
  kits/
    starter.toml
    rank_vip.toml
    gym_badge_1.toml
  lang/
    messages.toml
  data/
  dumps/
  backups/
```

- `config/`: 7 clubbed TOML config files (`discord.toml` stays isolated so you can share the other files safely without exposing secrets).
- `kits/`: One TOML file per kit (see [Categorized Kits](kits.md)).
- `lang/`: `messages.toml` containing all localized chat messages across 13 tables.
- `data/`: Local data folder for SQLite storage when configured under the mod directory.
- `dumps/`: Redacted diagnostic files created by `/ess dump`.
- `backups/`: Created automatically on demand when a corrupt `.toml` file is backed up as `<file>.toml.corrupt-<timestamp>.bak`, keeping `config/` and `lang/` clean.

## Five-Step First Setup

1. Open `config/core.toml` to enable or disable modules and review `[coexistence]`.
2. Adjust `config/gameplay.toml`, `config/social.toml`, and `config/economy.toml` as needed. Defaults are safe for Pixelmon servers out of the box.
3. Optional: follow [Discord Setup](discord-setup.md) to configure `config/discord.toml`.
4. Run `/ess reload` from console or OP to reload all 5 config files and `lang/messages.toml` live. Toggling modules in `config/core.toml` requires a server restart.
5. Verify with `/ess info`, `/ess discord test` (if enabled), and `/ess dump`.

## Essential Admin Commands

| Command | Purpose |
| --- | --- |
| `/ess info` | Show version, database backend, counts, and detected integrations. |
| `/ess reload` | Reload all 5 `config/*.toml` files, `lang/messages.toml`, text files, and DB caches. |
| `/ess dump` | Generate a redacted diagnostic report inside `dumps/`. |
| `/ess module list` | List all 16 modules and their enabled state. |
| `/ess discord test` | Validate bot token, channels, and webhooks without printing secrets. |
| `/settpr <min> <max>` | Set and save the current world's `/rtp` center inside `config/gameplay.toml`. |
| `/setworth <hand|item> <price>` | Update or remove an item price inside `config/economy.toml` `[worth_prices]`. |
