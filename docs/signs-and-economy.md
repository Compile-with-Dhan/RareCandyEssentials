# Signs and Economy Guide

`RareCandyEssentials` delegates every economy operation strictly to `RareCandyAPI` `EconomyHelper` (supporting `Impactor` natively, including offline UUID balances for `/baltop` and `/pay`).

## Coexistence with `RareCandyEcoBridge`

Keep these settings in `config/core.toml`:

```toml
[coexistence]
respect_ecobridge = true
enable_root_eco_commands = false
```

`RareCandyEcoBridge` owns `/eco` and `/ecobridge`, while `RareCandyEssentials` provides `/bal`, `/baltop`, `/pay`, `/paytoggle`, `/payconfirmtoggle`, `/worth`, `/setworth`, `/sell`, `/sellgui`, command costs, and all 16 sign types.

## Worth, Sell, and `/sellgui`

- Item prices live in `config/economy.toml` under `[worth_prices]`:

```toml
[worth_prices]
"minecraft:diamond" = "125.00"
"minecraft:emerald" = "100.00"
```

- Edit prices live with `/setworth <hand|item> <price>` (set `0` to remove).
- Keep `sell_protect_custom_items = true` in `config/economy.toml` so renamed, enchanted, or custom-component quest/raid items are skipped during `/sell all` and returned safely when closing `/sellgui`.

## Command Costs

Configure optional per-command charges in `config/economy.toml`:

```toml
[command_costs]
enabled = true

[command_costs.commands]
heal = "500"
repair = "1000"
```

Bypass permission: `rarecandyessentials.commandcost.bypass`.

## Interactive Essentials Signs (All 16 Types)

To create a sign:

1. Place a sign and type the 4 lines shown below.
2. Right-click the sign while holding `rarecandyessentials.signs.create.<type>` (default OP `2`).
3. The header formats in bold dark blue, the sign waxes automatically, and its record saves to `rce_signs` so players cannot forge or edit it.
4. Breaking a registered sign (or its supporting block) requires `rarecandyessentials.signs.break.<type>` and sneaking when `require_sneak_to_break = true`.

| Header | Line 2 | Line 3 | Line 4 | Default Use OP |
| --- | --- | --- | --- | --- |
| `[Buy]` | `<amount>` | `<item_id>` | `<price> [currency]` | `0` |
| `[Sell]` | `<amount\|all>` | `<item_id>` | `[price] [currency]` | `0` |
| `[Trade]` | `<offered>` | `<requested>:<stock>` | auto-filled owner | `0` |
| `[Balance]` | blank | blank | `[cost]` | `0` |
| `[Free]` | `<item_id>` | blank | blank | `0` |
| `[Disposal]` | blank | blank | blank | `0` |
| `[Kit]` | `<kit_name>` | blank | `[cost]` | `0` |
| `[Warp]` | `<warp_name>` | blank | `[cost]` | `0` |
| `[Heal]` | blank | blank | `[cost]` | `0` |
| `[Repair]` | `[hand\|all]` | blank | `[cost]` | `0` |
| `[Mail]` | blank | blank | blank | `0` |
| `[Time]` | `<day\|night\|ticks>` | blank | `[cost]` | `2` |
| `[Weather]` | `<sun\|rain\|storm>` | blank | `[cost]` | `2` |
| `[Gamemode]` | `<mode>` | blank | `[cost]` | `2` |
| `[Enchant]` | `<item\|any>` | `<enchant>:<level>` | `[cost]` | `2` |
| `[Spawnmob]` | `<amount>` | `<entity_id>` | `[cost]` | `2` |

### `[Trade]` Player Shop Example

- Line 1: `[Trade]`
- Line 2: `10 iron_ingot`
- Line 3: `$500:0`
- Line 4: leave blank (auto-filled with owner name)

The owner right-clicks to deposit stock (`stock` increments); buyers right-click to trade money for items atomically.
