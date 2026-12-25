# Custom Commands Bridge (`custom_commands.toml`)

Use `config/rarecandyessentials/config/custom_commands.toml` to wrap Pixelmon or third-party commands behind LuckPerms nodes, cooldowns, battle guards, economy costs, and typed argument validation.

## Starter Examples

Four Pixelmon examples are generated with `enabled = false` by default:

- `endbattle` (alias `eb`): runs `endbattle {player}` with `block_in_battle = false`.
- `pokehealme` (alias `pheal`): runs `pokeheal {player}` with `block_in_battle = true`.
- `openpc` (alias `mypc`): runs `pc {player}` with `block_in_battle = true`.
- `checkslot`: accepts `slot:int(1..6)` and runs `ivs {player} {arg1}` and `evs {player} {arg1}` with `forward_output = true`.

To enable one, set `enabled = true`, grant its LuckPerms node (for example `rarecandyessentials.custom.endbattle`), and restart the server to register newly enabled command literals.

## Argument Types

Define typed arguments under `args = [...]`:

- `"name:player"`: online player lookup with tab completion; rejects selectors and blank/invalid names.
- `"name:int(min..max)"`: integer strictly bounded between `min` and `max`.
- `"name:word"`: restricted token matching `^[A-Za-z0-9_.:-]+$` to prevent extra flags or spaces.
- `"name:greedy"`: free text; blocks control characters and blocks `@a`, `@e`, `@p`, `@r`, `@s` unless `allow_selectors = true`.

## Placeholders

- `{player}`: executing player username
- `{uuid}`: executing player UUID
- `{world}`: executing dimension ID
- `{x}`, `{y}`, `{z}`: integer coordinates
- `{arg1}`..`{argN}`: validated arguments
- `{args}`: all validated arguments joined by spaces

## Permissions & Safety

- Every command checks its configured `permission` node (default `rarecandyessentials.custom.<name>`), strictly honoring `strict_luckperms_mode`.
- Bypass cooldown: `rarecandyessentials.custom.cooldown.bypass` (OP 2).
- Bypass cost: `rarecandyessentials.custom.cost.bypass` (OP 2).
- `run_as = "CONSOLE"` logs every execution when `audit_console_executions = true`.
- Economy charges are refunded automatically if execution fails.
- Recursion depth is capped at `2` to prevent infinite loops.
- Inspect status live with `/ess customcommands` (alias `/ess cc`).
