# Categorized Kits Guide

RareCandyEssentials includes a PlayerKits 2-style categorized kit system backed by TOML files and persistent database claim tracking (`rce_kit_claims`).

## Directory Layout

- `config/rarecandyessentials/config/kits.toml`: global kit settings and category definitions (`starter`, `rank`, `gym`, `event`, plus custom categories).
- `config/rarecandyessentials/kits/<id>.toml`: one file per kit. Example files (`starter.toml`, `rank_vip.toml`, `gym_badge_1.toml`) are created only when the `kits/` folder is empty and no legacy database kits exist.
- Existing rows in SQLite/MySQL `rce_kits` are exported automatically into `kits/<id>.toml` under category `starter` if no matching file exists on disk.

## Item Formats

Each entry in `items = [...]` accepts either format:

1. Shorthand string (hand-editable): `"minecraft:cooked_beef x16"`, `"pixelmon:ultra_ball x10"`, or `"minecraft:diamond"` (count defaults to `1`).
2. Lossless 1.21.1 SNBT string (generated automatically by `/kit create` and `/kit setitems` using `ItemStack.CODEC` + `NbtOps`), preserving enchantments, custom names, lore, `custom_model_data`, potions, and Pixelmon item components.

Items belonging to uninstalled mods are logged and skipped without crashing the server.

## Command Rewards

Kits can execute console commands when claimed:

- `commands = ["eco give {player} 500"]`
- `command_descriptions = ["$500 bonus currency"]`

Supported placeholders: `{player}`, `{uuid}`, `{kit}`.

## Player Menus

- `/kits` or `/kit`: opens `KitCategoryGui` showing claimable counts per category.
- `/kits <category>`: opens `KitListGui` for that category directly.
- Left-click a kit to claim (paid kits prompt `ConfirmGui` first). Right-click to open `KitPreviewGui`.
- `/kit preview <name>`: opens preview directly.

## Admin Commands (`rarecandyessentials.kit.admin`, OP 2)

- `/kit create <id> [category]`: snapshots inventory, armor, and offhand into `kits/<id>.toml`.
- `/kit setitems <id>`: replaces items from current inventory.
- `/kit setcategory <id> <category>`
- `/kit setcooldown <id> <seconds>`
- `/kit setcost <id> <amount> [currency]`
- `/kit setonetime <id> <true|false>`
- `/kit setfirstjoin <id> <true|false>`
- `/kit seticon <id>`: uses held main-hand item.
- `/kit addcmd <id> <command>` and `/kit clearcmds <id>`
- `/kit edit <id>`: opens visual `KitEditorGui`.
- `/kit delete <id>`
- `/kit give <player> <id>`: console-safe grant bypassing permission, cooldown, and cost.
- `/kit reset <player> <id|all>`: clears claim/cooldown rows in `rce_kit_claims` (supports fuzzy player lookup).
- `/kit category create <id> <displayName>` and `/kit category delete <id>` (preserves TOML comments).
