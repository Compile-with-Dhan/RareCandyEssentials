# RareCandyEssentials Permissions Guide

Complete permission reference and LuckPerms NeoForge setup guide for `RareCandyEssentials` (`1.2.0-rc.4`) backed by `RareCandyAPI` (`2.2.6`).

## How Permission Resolution Works

1. Every command, bypass, exempt, kit, warp, sign, and Discord check in `RareCandyEssentials` routes through `EssentialsPermissions`, which delegates strictly to `RareCandyAPI` `PermissionHelper` and `CommandHelper.requirePermission`.
2. `EssentialsPermissionNodes` registers every static `rarecandyessentials.*` node via NeoForge `PermissionGatherEvent.Nodes` so LuckPerms auto-discovers them in `/lp editor`.
2. When LuckPerms is installed, `LuckPermsBridge` evaluates `user.getCachedData().getPermissionData().checkPermission(node)`:
   - `Tristate.TRUE` grants access immediately.
   - `Tristate.FALSE` denies access immediately and never falls back to OP level `0` or `2`.
   - `Tristate.UNDEFINED` falls back to the node's default OP level (`0` for regular player nodes, `2` for staff/admin/bypass/exempt nodes).
3. Wildcard nodes such as `rarecandyessentials.*`, `rarecandyessentials.kits.*`, and `rarecandyessentials.warps.*` are resolved natively by LuckPerms while preserving explicit negations (`-rarecandyessentials.command.ban`, `-rarecandyessentials.warps.secret`, `-rarecandyessentials.kits.vip`).
4. Full-access administrators using LuckPerms should be granted `rarecandyessentials.*` rather than only `rarecandyessentials.admin`. `EssentialsPermissions` intentionally does not fall back to `rarecandyessentials.admin` when checking specific nodes, so explicit per-node negations always work even on OP 2 accounts.
5. Console and command blocks satisfy `CommandHelper.requirePermission(node, opLevel)` via `source.hasPermission(opLevel)`.
6. Numeric home limits use `PermissionHelper.getHighestNumericPermission`, which reads LuckPerms' flattened cached permission map (including inherited group permissions and respecting `false` negations).
7. Chat formatting resolves `PermissionHelper.getPrefix(player)`, `PermissionHelper.getSuffix(player)`, and `PermissionHelper.getPrimaryGroup(player)` (lowercased to match `groupChatFormats` keys, which are normalized to lowercase on load).

## Dynamic and Wildcard Nodes

| Pattern | Default OP | Description |
| --- | --- | --- |
| `rarecandyessentials.*` | `2` | LuckPerms wildcard granting all RareCandyEssentials nodes unless explicitly negated. |
| `rarecandyessentials.sethome.multiple.<N>` | `0` (via numeric lookup) | Sets a player's maximum home limit to `<N>` (for example `rarecandyessentials.sethome.multiple.10`). Highest `true` inherited value wins, floored against `defaultMaxHomes`. |
| `rarecandyessentials.sethome.multiple.unlimited` | `2` | Grants unlimited homes, overriding numeric limits. |
| `rarecandyessentials.warps.*` | `2` | Wildcard granting access to all warps when `perWarpPermission` is `true`. |
| `rarecandyessentials.warps.<name>` | `2` | Access to a specific lowercase warp when `perWarpPermission` is `true`. |
| `rarecandyessentials.kits.*` | `2` | Wildcard granting access to all kits. |
| `rarecandyessentials.kit.<id>` | `0` | Access to a specific lowercase kit file (`kits/<id>.toml`). Negate with `-rarecandyessentials.kit.<id>` to restrict a kit. |
| `rarecandyessentials.kit.admin` | `2` | Full access to `/kit create`, `setitems`, `setcategory`, `setcooldown`, `setcost`, `setonetime`, `setfirstjoin`, `seticon`, `addcmd`, `clearcmds`, `edit`, `delete`, `give`, `reset`, and `category`. |
| `rarecandyessentials.kit.cooldown.bypass` | `2` | Bypass kit cooldowns (legacy `rarecandyessentials.kits.cooldown.bypass` also accepted). |
| `rarecandyessentials.kit.cost.bypass` | `2` | Bypass economy cost on paid kits. |
| `rarecandyessentials.kits.<name>` | `0` | Legacy kit access pattern retained for backward compatibility. |
| `rarecandyessentials.custom.<name>` | `2` | Access to wrapped commands configured in `config/custom_commands.toml`. |
| `rarecandyessentials.custom.cooldown.bypass` | `2` | Bypass cooldowns on custom commands. |
| `rarecandyessentials.custom.cost.bypass` | `2` | Bypass economy costs on custom commands. |
| `rarecandyessentials.signs.create.<type>` | `2` | Permission to activate/create a sign of `<type>`. |
| `rarecandyessentials.signs.use.<type>` | `0` (standard) / `2` (admin) | Permission to use a sign of `<type>`. Admin sign types (`time`, `weather`, `gamemode`, `enchant`, `spawnmob`) default to OP `2`; the other 11 default to OP `0`. |
| `rarecandyessentials.signs.break.<type>` | `2` | Permission to break or `/editsign` a registered sign of `<type>`. |
| `rarecandyessentials.commandcooldown.bypass.<cmd>` | `2` | Bypasses configured cooldown in `commandCooldowns` for normalized command label `<cmd>`. |

### All 16 Essentials Sign Types

Standard sign types (`signs.use.<type>` defaults to OP `0`):
- `buy`, `sell`, `trade`, `balance`, `free`, `disposal`, `kit`, `warp`, `heal`, `repair`, `mail`

Admin sign types (`signs.use.<type>` defaults to OP `2`):
- `time`, `weather`, `gamemode`, `enchant`, `spawnmob`

## Full Permission Node Reference

### Core and Admin

| Node | Default OP | Description |
| --- | --- | --- |
| `rarecandyessentials.admin` | `2` | Access to `/ess info` and `/ess import ftb` subcommands. |
| `rarecandyessentials.command.reload` | `2` | Reload all 5 `config/*.toml` files and `lang/messages.toml` via `/ess reload`. |
| `rarecandyessentials.command.module` | `2` | View, enable, or disable modules via `/ess module`. |
| `rarecandyessentials.command.debug` | `2` | Toggle verbose debug logging via `/ess debug`. |
| `rarecandyessentials.command.spawn` | `0` | Teleport to spawn via `/spawn`. |
| `rarecandyessentials.command.spawn.others` | `2` | Send another player to spawn via `/spawn <player>`. |
| `rarecandyessentials.command.setspawn` | `2` | Set global or group spawn via `/setspawn`. |
| `rarecandyessentials.command.motd` | `0` | View server MOTD via `/motd`. |
| `rarecandyessentials.command.rules` | `0` | View server rules via `/rules`. |
| `rarecandyessentials.command.info` | `0` | View server info pages via `/info`. |
| `rarecandyessentials.command.help` | `0` | View paginated help via `/ehelp`. |
| `rarecandyessentials.commandcooldown.bypass` | `2` | Bypass all generic `commandCooldowns` entries. |

### Teleportation, Homes, Warps, and Navigation

| Node | Default OP | Description |
| --- | --- | --- |
| `rarecandyessentials.command.back` | `0` | Return to previous teleport/death location via `/back`. |
| `rarecandyessentials.command.tpa` | `0` | Send a teleport request via `/tpa`. |
| `rarecandyessentials.command.tpahere` | `0` | Request a player teleport to you via `/tpahere`. |
| `rarecandyessentials.command.tpaccept` | `0` | Accept a pending teleport request via `/tpaccept`. |
| `rarecandyessentials.command.tpdeny` | `0` | Deny a pending teleport request via `/tpdeny`. |
| `rarecandyessentials.command.tpcancel` | `0` | Cancel an outgoing teleport request via `/tpcancel` or `/tpacancel`. |
| `rarecandyessentials.command.tptoggle` | `0` | Toggle incoming teleport requests via `/tptoggle`. |
| `rarecandyessentials.command.tpauto` | `0` | Toggle auto-accept for incoming TPA requests via `/tpauto`. |
| `rarecandyessentials.command.tp` | `2` | Admin teleport command (`/etp`, or `/tp` if overridden). |
| `rarecandyessentials.command.tpo` | `2` | Override-teleport to a player bypassing `/tptoggle`. |
| `rarecandyessentials.command.tphere` | `2` | Teleport a player to you via `/tphere`. |
| `rarecandyessentials.command.tpohere` | `2` | Override-teleport a player to you via `/tpohere`. |
| `rarecandyessentials.command.tppos` | `2` | Teleport to exact coordinates via `/tppos`. |
| `rarecandyessentials.command.tpall` | `2` | Teleport all online players to you via `/tpall`. |
| `rarecandyessentials.command.tpaall` | `2` | Send `/tpahere` requests to all visible online players via `/tpaall`. |
| `rarecandyessentials.command.tpoffline` | `2` | Teleport to an offline player's last logout location via `/tpoffline`. |
| `rarecandyessentials.command.sethome` | `0` | Create or overwrite a home via `/sethome`. |
| `rarecandyessentials.command.home` | `0` | Teleport to a home via `/home`. |
| `rarecandyessentials.command.delhome` | `0` | Delete a home via `/delhome`. |
| `rarecandyessentials.command.homes` | `0` | List your homes via `/homes`. |
| `rarecandyessentials.home.others` | `2` | Teleport to another player's home. |
| `rarecandyessentials.delhome.others` | `2` | Delete another player's home. |
| `rarecandyessentials.homes.others` | `2` | List another player's homes. |
| `rarecandyessentials.sethome.multiple.unlimited` | `2` | Unlimited homes. |
| `rarecandyessentials.command.warp` | `0` | Teleport to a warp via `/warp`. |
| `rarecandyessentials.command.warps` | `0` | List available warps via `/warps`. |
| `rarecandyessentials.command.setwarp` | `2` | Create or update a warp via `/setwarp`. |
| `rarecandyessentials.command.delwarp` | `2` | Delete a warp via `/delwarp`. |
| `rarecandyessentials.command.warp.others` | `2` | Teleport another player to a warp. |
| `rarecandyessentials.warps.*` | `2` | Wildcard access to all warps when `perWarpPermission` is enabled. |
| `rarecandyessentials.command.top` | `2` | Teleport to highest safe block above via `/top`. |
| `rarecandyessentials.command.jump` | `2` | Teleport to targeted block via `/jump`. |
| `rarecandyessentials.command.thru` | `2` | Pass through targeted wall via `/thru`. |
| `rarecandyessentials.command.ascend` | `2` | Move up floors via `/ascend`. |
| `rarecandyessentials.command.descend` | `2` | Move down floors via `/descend`. |
| `rarecandyessentials.teleport.warmup.bypass` | `2` | Skip teleport warmup timer. |
| `rarecandyessentials.teleport.cooldown.bypass` | `2` | Skip teleport cooldown timer. |
| `rarecandyessentials.teleport.inbattle.bypass` | `2` | Teleport while in a Pixelmon battle. |

### Chat, Messaging, Nicknames, AFK, Mail, and Social

| Node | Default OP | Description |
| --- | --- | --- |
| `rarecandyessentials.command.msg` | `0` | Send private messages (`/emsg`, `/etell`, `/ewhisper`, or root if overridden). |
| `rarecandyessentials.command.reply` | `0` | Reply to last private message (`/r`, `/reply`). |
| `rarecandyessentials.command.msgtoggle` | `0` | Toggle incoming private messages via `/msgtoggle`. |
| `rarecandyessentials.command.ignore` | `0` | Ignore or unignore players via `/ignore`. |
| `rarecandyessentials.command.afk` | `0` | Toggle AFK status via `/afk`. |
| `rarecandyessentials.command.mail` | `0` | Read, send, and clear offline mail via `/mail`. |
| `rarecandyessentials.command.list` | `0` | List online visible players via `/list`. |
| `rarecandyessentials.command.ping` | `0` | Check your latency via `/ping`. |
| `rarecandyessentials.command.suicide` | `0` | End your own character via `/suicide`. |
| `rarecandyessentials.command.helpop` | `0` | Send a help request to online staff via `/helpop`. |
| `rarecandyessentials.command.me` | `0` | Send an emote action (`/eme`, or `/me` if overridden). |
| `rarecandyessentials.chat.shout` | `0` | Prefix chat with `!` for global shout when `chatRadius > 0`. |
| `rarecandyessentials.playtime` | `0` | View your own playtime via `/playtime`. |
| `rarecandyessentials.playtime.others` | `2` | View another player's playtime via `/playtime <player>`. |
| `rarecandyessentials.staffchat` | `2` | Send messages or toggle staff chat via `/staffchat` or `/sc`. |
| `rarecandyessentials.socialspy` | `2` | Toggle private message spy mode via `/socialspy`. |
| `rarecandyessentials.command.nick` | `2` | Set or reset your nickname via `/nick`. |
| `rarecandyessentials.nick.others` | `2` | Set or reset another player's nickname. |
| `rarecandyessentials.command.realname` | `2` | Look up real usernames by nickname via `/realname`. |
| `rarecandyessentials.command.broadcast` | `2` | Broadcast a server-wide announcement via `/broadcast`. |
| `rarecandyessentials.command.broadcastworld` | `2` | Broadcast to current or target dimension via `/broadcastworld`. |
| `rarecandyessentials.command.seen` | `2` | View player last seen/online status via `/seen`. |
| `rarecandyessentials.seen.extra` | `2` | Include IP/coordinates in `/seen` output. |
| `rarecandyessentials.command.whois` | `2` | Inspect player details via `/whois`. |
| `rarecandyessentials.command.near` | `2` | List nearby players via `/near`. |
| `rarecandyessentials.command.ping.others` | `2` | Check another player's latency. |
| `rarecandyessentials.mail.sendall` | `2` | Send offline mail to all known players. |
| `rarecandyessentials.helpop.receive` | `2` | Receive `/helpop` staff alerts. |
| `rarecandyessentials.msg.color` | `2` | Allow color codes in private messages. |
| `rarecandyessentials.msgtoggle.bypass` | `2` | Message players who enabled `/msgtoggle`. |
| `rarecandyessentials.ignore.exempt` | `2` | Cannot be ignored in chat, PMs, or TPA. |
| `rarecandyessentials.nick.color` | `2` | Allow legacy color codes in nicknames. |
| `rarecandyessentials.nick.rgb` | `2` | Allow hex RGB codes in nicknames. |
| `rarecandyessentials.nick.format` | `2` | Allow bold/italic/underline formatting in nicknames. |
| `rarecandyessentials.nick.impersonate` | `2` | Allow blacklisted or matching-username nicknames. |
| `rarecandyessentials.afk.kickexempt` | `2` | Exempt from `afkAutoKickSeconds`. |
| `rarecandyessentials.chat.color` | `2` | Allow color codes in public chat when formatting is enabled. |

### Moderation, Jails, Vanish, and Inspection

| Node | Default OP | Description |
| --- | --- | --- |
| `rarecandyessentials.command.ban` | `2` | Permanently ban a player. |
| `rarecandyessentials.command.tempban` | `2` | Temporarily ban a player. |
| `rarecandyessentials.command.unban` | `2` | Unban a player. |
| `rarecandyessentials.command.banip` | `2` | Ban an IP address. |
| `rarecandyessentials.command.unbanip` | `2` | Unban an IP address. |
| `rarecandyessentials.command.kick` | `2` | Kick a player. |
| `rarecandyessentials.command.kickall` | `2` | Kick all non-exempt online players. |
| `rarecandyessentials.command.mute` | `2` | Mute or temporarily mute a player. |
| `rarecandyessentials.command.unmute` | `2` | Unmute a player. |
| `rarecandyessentials.command.history` | `2` | Inspect a player's punishment history. |
| `rarecandyessentials.command.setjail` | `2` | Create a jail location. |
| `rarecandyessentials.command.deljail` | `2` | Delete a jail location. |
| `rarecandyessentials.command.jails` | `2` | List all jails. |
| `rarecandyessentials.command.jail` | `2` | Jail or unjail a player (`/jail`, `/togglejail`). |
| `rarecandyessentials.command.unjail` | `2` | Release a player from jail. |
| `rarecandyessentials.command.vanish` | `2` | Toggle vanish for yourself (`/vanish`, `/v`). |
| `rarecandyessentials.command.vanish.others` | `2` | Toggle vanish for another player. |
| `rarecandyessentials.vanish.see` | `2` | Staff vanish-visibility flag (see online count / placeholder state). |
| `rarecandyessentials.command.invsee` | `2` | Inspect a player's inventory. |
| `rarecandyessentials.invsee.modify` | `2` | Edit items inside `/invsee`. |
| `rarecandyessentials.command.enderchest` | `2` | Open your own ender chest (`/enderchest`, `/ec`). |
| `rarecandyessentials.enderchest.others` | `2` | View another player's ender chest. |
| `rarecandyessentials.enderchest.modify.others` | `2` | Edit another player's ender chest. |
| `rarecandyessentials.command.clearinventory` | `2` | Clear your own inventory (`/clearinventory`, `/ci`). |
| `rarecandyessentials.clearinventory.others` | `2` | Clear another player's inventory. |
| `rarecandyessentials.clearinventory.exempt` | `2` | Protected from others clearing inventory. |
| `rarecandyessentials.command.sudo` | `2` | Force another player to run a command or chat. |
| `rarecandyessentials.ban.exempt` | `2` | Exempt from `/ban`, `/tempban`, and `/banip`. |
| `rarecandyessentials.kick.exempt` | `2` | Exempt from `/kick` and `/kickall`. |
| `rarecandyessentials.mute.exempt` | `2` | Exempt from `/mute`. |
| `rarecandyessentials.jail.exempt` | `2` | Exempt from `/jail`. |
| `rarecandyessentials.sudo.exempt` | `2` | Exempt from `/sudo`. |

### Kits, Portable Workstations, Player Utility, and Item Tools

| Node | Default OP | Description |
| --- | --- | --- |
| `rarecandyessentials.kit` | `0` | Claim or preview a kit (`/kit`, `/showkit`). |
| `rarecandyessentials.kits` | `0` | List or browse kits (`/kits`). |
| `rarecandyessentials.kit.others` | `2` | Give a kit to another player. |
| `rarecandyessentials.command.createkit` | `2` | Create a kit from your inventory via `/createkit`. |
| `rarecandyessentials.command.delkit` | `2` | Delete a kit via `/delkit`. |
| `rarecandyessentials.kits.*` | `2` | Wildcard access to all kits. |
| `rarecandyessentials.kits.bypass` | `2` | Bypass per-kit permissions and one-time restrictions. |
| `rarecandyessentials.kits.cooldown.bypass` | `2` | Bypass kit cooldown timers. |
| `rarecandyessentials.compass` | `0` | Display facing direction via `/compass`. |
| `rarecandyessentials.depth` | `0` | Display sea-level depth via `/depth`. |
| `rarecandyessentials.getpos` | `0` | Display coordinates via `/getpos`. |
| `rarecandyessentials.disposal` | `0` | Open disposal trash container via `/disposal`. |
| `rarecandyessentials.recipe` | `0` | Look up crafting recipe via `/recipe`. |
| `rarecandyessentials.hat` | `0` | Wear held item as helmet via `/hat`. |
| `rarecandyessentials.condense` | `0` | Condense materials into blocks via `/condense`. |
| `rarecandyessentials.workbench` | `0` | Open portable crafting table via `/workbench`. |
| `rarecandyessentials.anvil` | `2` | Open portable anvil via `/anvil`. |
| `rarecandyessentials.cartography` | `2` | Open portable cartography table via `/cartography`. |
| `rarecandyessentials.grindstone` | `2` | Open portable grindstone via `/grindstone`. |
| `rarecandyessentials.loom` | `2` | Open portable loom via `/loom`. |
| `rarecandyessentials.smithingtable` | `2` | Open portable smithing table via `/smithingtable`. |
| `rarecandyessentials.stonecutter` | `2` | Open portable stonecutter via `/stonecutter`. |
| `rarecandyessentials.command.heal` | `2` | Heal yourself via `/heal`. |
| `rarecandyessentials.command.heal.others` | `2` | Heal another player. |
| `rarecandyessentials.command.feed` | `2` | Restore hunger for yourself via `/feed`. |
| `rarecandyessentials.command.feed.others` | `2` | Restore hunger for another player. |
| `rarecandyessentials.command.fly` | `2` | Toggle creative flight for yourself via `/fly`. |
| `rarecandyessentials.command.fly.others` | `2` | Toggle creative flight for another player. |
| `rarecandyessentials.command.speed` | `2` | Adjust walk or fly speed (`/speed`, `/walkspeed`, `/flyspeed`). |
| `rarecandyessentials.command.god` | `2` | Toggle god mode for yourself via `/god`. |
| `rarecandyessentials.command.god.others` | `2` | Toggle god mode for another player. |
| `rarecandyessentials.command.gamemode` | `2` | Change game mode (`/egamemode`, `/gms`, `/gmc`, `/gma`, `/gmsp`). |
| `rarecandyessentials.command.ext` | `2` | Extinguish fire on self or target via `/ext`. |
| `rarecandyessentials.command.burn` | `2` | Ignite target via `/burn`. |
| `rarecandyessentials.command.exp` | `2` | View or modify experience via `/eexp`. |
| `rarecandyessentials.command.rest` | `2` | Reset phantom insomnia timer via `/rest`. |
| `rarecandyessentials.command.nightvision` | `2` | Toggle night vision (`/nv`, `/nightvision`). |
| `rarecandyessentials.command.repair` | `2` | Repair held or all items via `/repair`. |
| `rarecandyessentials.command.rename` | `2` | Rename held item via `/rename`. |
| `rarecandyessentials.rename.color` | `2` | Allow legacy color codes in `/rename`. |
| `rarecandyessentials.rename.rgb` | `2` | Allow hex RGB codes in `/rename`. |
| `rarecandyessentials.rename.format` | `2` | Allow formatting codes in `/rename`. |
| `rarecandyessentials.command.lore` | `2` | Edit held item lore via `/lore`. |
| `rarecandyessentials.command.enchant` | `2` | Enchant held item via `/eenchant`. |
| `rarecandyessentials.enchant.unsafe` | `2` | Allow unsafe enchantments when enabled in config. |
| `rarecandyessentials.command.give` | `2` | Give items to a player (`/egive`, or `/give` if overridden). |
| `rarecandyessentials.command.item` | `2` | Give items to yourself (`/i`, `/item`). |
| `rarecandyessentials.command.more` | `2` | Fill held item stack to max via `/more`. |
| `rarecandyessentials.command.skull` | `2` | Obtain a player head (`/skull`, `/head`). |
| `rarecandyessentials.command.book` | `2` | Unlock a signed book via `/book`. |
| `rarecandyessentials.book.others` | `2` | Unlock books authored by other players. |
| `rarecandyessentials.command.break` | `2` | Break targeted block via `/break`. |
| `rarecandyessentials.break.bedrock` | `2` | Allow `/break` on bedrock. |
| `rarecandyessentials.command.powertool` | `2` | Bind commands to held item via `/powertool`. |
| `rarecandyessentials.command.unlimited` | `2` | Toggle unlimited item placement via `/unlimited`. |
| `rarecandyessentials.heal.cooldown.bypass` | `2` | Bypass `healCooldownSeconds`. |
| `rarecandyessentials.feed.cooldown.bypass` | `2` | Bypass `feedCooldownSeconds`. |
| `rarecandyessentials.repair.cooldown.bypass` | `2` | Bypass `repairCooldownSeconds`. |

### World, Entities, Diagnostics, and Death Handling

| Node | Default OP | Description |
| --- | --- | --- |
| `rarecandyessentials.itemdb` | `0` | Inspect registry ID and metadata of held item via `/itemdb`. |
| `rarecandyessentials.command.time` | `2` | Set world time (`/etime`, `/day`, `/night`). |
| `rarecandyessentials.command.weather` | `2` | Set world weather (`/eweather`, `/sun`, `/rain`, `/thunder`). |
| `rarecandyessentials.command.ptime` | `2` | Set personal client time via `/ptime`. |
| `rarecandyessentials.command.ptime.others` | `2` | Set another player's personal time. |
| `rarecandyessentials.command.pweather` | `2` | Set personal client weather via `/pweather`. |
| `rarecandyessentials.command.pweather.others` | `2` | Set another player's personal weather. |
| `rarecandyessentials.command.kill` | `2` | Kill a target player (`/ekill`, or `/kill` if overridden). |
| `rarecandyessentials.kill.exempt` | `2` | Exempt from `/ekill`. |
| `rarecandyessentials.command.killall` | `2` | Remove matching entities via `/killall`. |
| `rarecandyessentials.killall.pixelmon` | `2` | Allow `/killall` to target explicit `pixelmon:*` entity IDs. |
| `rarecandyessentials.command.butcher` | `2` | Remove hostile mobs via `/butcher`. |
| `rarecandyessentials.command.remove` | `2` | Remove entities by category via `/remove`. |
| `rarecandyessentials.command.spawnmob` | `2` | Spawn entities via `/spawnmob`. |
| `rarecandyessentials.command.lightning` | `2` | Strike lightning (`/lightning`, `/smite`, `/thor`). |
| `rarecandyessentials.command.fireball` | `2` | Launch a fireball via `/fireball`. |
| `rarecandyessentials.command.nuke` | `2` | Drop TNT rain via `/nuke`. |
| `rarecandyessentials.command.antioch` | `2` | Launch a primed TNT grenade via `/antioch`. |
| `rarecandyessentials.command.kittycannon` | `2` | Launch an explosive cat via `/kittycannon`. |
| `rarecandyessentials.command.beezooka` | `2` | Launch an explosive bee via `/beezooka`. |
| `rarecandyessentials.command.spawner` | `2` | Change targeted mob spawner entity via `/spawner`. |
| `rarecandyessentials.command.tree` | `2` | Grow a tree at target block (`/tree`, `/bigtree`). |
| `rarecandyessentials.command.ice` | `2` | Freeze nearby water via `/ice`. |
| `rarecandyessentials.command.snow` | `2` | Place nearby snow layers via `/snow`. |
| `rarecandyessentials.command.gc` | `2` | Show server TPS, MSPT, memory, and chunk stats (`/gc`, `/lag`, `/mem`). |
| `rarecandyessentials.world` | `2` | Teleport to another dimension via `/world`. |
| `rarecandyessentials.world.others` | `2` | Teleport another player to another dimension. |
| `rarecandyessentials.worlds` | `2` | List loaded dimensions via `/worlds`. |
| `rarecandyessentials.keepinv` | `2` | Keep inventory on death when gamerule `keepInventory` is false. |
| `rarecandyessentials.keepxp` | `2` | Keep experience on death when gamerule `keepInventory` is false. |

### Economy, Worth, Sell, and Signs

| Node | Default OP | Description |
| --- | --- | --- |
| `rarecandyessentials.balance` | `0` | Check your balance via `/balance` or `/bal`. |
| `rarecandyessentials.balance.others` | `2` | Check another player's balance. |
| `rarecandyessentials.balancetop` | `0` | View balance leaderboard (`/balancetop`, `/baltop`). |
| `rarecandyessentials.pay` | `0` | Pay another player via `/pay`. |
| `rarecandyessentials.paytoggle` | `0` | Toggle incoming payments via `/paytoggle`. |
| `rarecandyessentials.paytoggle.bypass` | `2` | Send payments bypassing `/paytoggle`. |
| `rarecandyessentials.payconfirmtoggle` | `0` | Toggle confirmation threshold via `/payconfirmtoggle`. |
| `rarecandyessentials.worth` | `0` | Check sell value of an item via `/worth`. |
| `rarecandyessentials.command.setworth` | `2` | Update item worth in `config/economy.toml` `[worth_prices]` via `/setworth`. |
| `rarecandyessentials.sell` | `0` | Sell held or matching items via `/sell`. |
| `rarecandyessentials.sellgui` | `0` | Open 4-row sell container via `/sellgui`. |
| `rarecandyessentials.commandcost.bypass` | `2` | Bypass configured `commandCosts`. |
| `rarecandyessentials.command.editsign` | `2` | Edit lines on an unlocked sign via `/editsign`. |

### Discord Bridge (Phase 9)

| Node | Default OP | Description |
| --- | --- | --- |
| `rarecandyessentials.command.discord` | `0` | View Discord bridge or link status via `/discord`. |
| `rarecandyessentials.discord.link` | `0` | Generate a link code or unlink via `/discord link` and `/discord unlink`. |
| `rarecandyessentials.command.discord.admin` | `2` | Run `/ess discord status`, `/ess discord test`, and `/ess discord reload`. |

### Phase 10 (RTP, Core Parity, Visual GUIs, and Discord Power Pack)

| Node | Default OP | Description |
| --- | --- | --- |
| `rarecandyessentials.rtp` | `0` | Randomly teleport to a safe location via `/rtp` or `/tpr`. |
| `rarecandyessentials.rtp.anyworld` | `2` | Bypass `rtpAllowedWorlds` allowlist. |
| `rarecandyessentials.rtp.cooldown.bypass` | `2` | Bypass `rtpCooldownSeconds`. |
| `rarecandyessentials.settpr` | `2` | Set RTP center and radius per world via `/settpr`. |
| `rarecandyessentials.renamehome` | `0` | Rename a saved home via `/renamehome`. |
| `rarecandyessentials.home.bed` | `0` | Teleport to bed or respawn anchor via `/home bed`. |
| `rarecandyessentials.back.onteleport` | `0` | Return to prior teleport location when `splitBackPermissions` is `true`. |
| `rarecandyessentials.back.ondeath` | `2` | Return to death location when `splitBackPermissions` is `true`. |
| `rarecandyessentials.clearinventoryconfirmtoggle` | `0` | Toggle 30-second double-confirm before `/ci`. |
| `rarecandyessentials.staffgui` | `2` | Open the visual staff player browser via `/staffgui`. |
| `rarecandyessentials.discord.broadcast` | `2` | Send announcements via `/discord broadcast`. |
| `rarecandyessentials.discord.resync` | `2` | Resync Discord roles and nicknames via `/discord resync`. |
| `rarecandyessentials.discord.linkbypass` | `2` | Bypass opt-in `requireLinkToJoin` Discord gate. |

### Batch 1 (`1.2.0-rc.3`)

| Node | Default OP | Description |
| --- | --- | --- |
| `rarecandyessentials.sethome.unsafe` | `2` | Bypass lava/hazard/void/air-gap checks on `/sethome`. |
| `rarecandyessentials.home.unsafe` | `2` | Bypass lava/hazard/void safety cancellation on `/home` teleport. |
| `rarecandyessentials.tpoff` | `2` | Teleport to an offline player's last saved or playerdata logout location via `/tpoff`. |
| `rarecandyessentials.tell` | `0` | Send private messages via `/etell` (and `/tell` when overridden). |
| `rarecandyessentials.say` | `2` | Broadcast formatted messages via `/esay` (and `/say` when overridden). |

## Copy-Paste LuckPerms Group Setup

Run these commands in order from console after creating your groups. Adjust prefix strings, home limits, and kit names to match your server.

### default

```text
/lp group default permission set rarecandyessentials.command.spawn true
/lp group default permission set rarecandyessentials.command.motd true
/lp group default permission set rarecandyessentials.command.rules true
/lp group default permission set rarecandyessentials.command.info true
/lp group default permission set rarecandyessentials.command.help true
/lp group default permission set rarecandyessentials.command.back true
/lp group default permission set rarecandyessentials.command.tpa true
/lp group default permission set rarecandyessentials.command.tpahere true
/lp group default permission set rarecandyessentials.command.tpaccept true
/lp group default permission set rarecandyessentials.command.tpdeny true
/lp group default permission set rarecandyessentials.command.tpcancel true
/lp group default permission set rarecandyessentials.command.tptoggle true
/lp group default permission set rarecandyessentials.command.tpauto true
/lp group default permission set rarecandyessentials.command.sethome true
/lp group default permission set rarecandyessentials.command.home true
/lp group default permission set rarecandyessentials.command.delhome true
/lp group default permission set rarecandyessentials.command.homes true
/lp group default permission set rarecandyessentials.sethome.multiple.3 true
/lp group default permission set rarecandyessentials.command.warp true
/lp group default permission set rarecandyessentials.command.warps true
/lp group default permission set rarecandyessentials.command.msg true
/lp group default permission set rarecandyessentials.tell true
/lp group default permission set rarecandyessentials.command.reply true
/lp group default permission set rarecandyessentials.command.msgtoggle true
/lp group default permission set rarecandyessentials.command.ignore true
/lp group default permission set rarecandyessentials.command.afk true
/lp group default permission set rarecandyessentials.command.mail true
/lp group default permission set rarecandyessentials.command.list true
/lp group default permission set rarecandyessentials.command.ping true
/lp group default permission set rarecandyessentials.command.helpop true
/lp group default permission set rarecandyessentials.command.me true
/lp group default permission set rarecandyessentials.chat.shout true
/lp group default permission set rarecandyessentials.playtime true
/lp group default permission set rarecandyessentials.command.discord true
/lp group default permission set rarecandyessentials.discord.link true
/lp group default permission set rarecandyessentials.rtp true
/lp group default permission set rarecandyessentials.renamehome true
/lp group default permission set rarecandyessentials.home.bed true
/lp group default permission set rarecandyessentials.back.onteleport true
/lp group default permission set rarecandyessentials.clearinventoryconfirmtoggle true
/lp group default permission set rarecandyessentials.kit true
/lp group default permission set rarecandyessentials.kits true
/lp group default permission set rarecandyessentials.kits.starter true
/lp group default permission set rarecandyessentials.compass true
/lp group default permission set rarecandyessentials.depth true
/lp group default permission set rarecandyessentials.getpos true
/lp group default permission set rarecandyessentials.disposal true
/lp group default permission set rarecandyessentials.recipe true
/lp group default permission set rarecandyessentials.workbench true
/lp group default permission set rarecandyessentials.itemdb true
/lp group default permission set rarecandyessentials.balance true
/lp group default permission set rarecandyessentials.balancetop true
/lp group default permission set rarecandyessentials.pay true
/lp group default permission set rarecandyessentials.paytoggle true
/lp group default permission set rarecandyessentials.payconfirmtoggle true
/lp group default permission set rarecandyessentials.worth true
/lp group default permission set rarecandyessentials.sell true
/lp group default permission set rarecandyessentials.sellgui true
/lp group default permission set rarecandyessentials.signs.use.buy true
/lp group default permission set rarecandyessentials.signs.use.sell true
/lp group default permission set rarecandyessentials.signs.use.trade true
/lp group default permission set rarecandyessentials.signs.use.balance true
/lp group default permission set rarecandyessentials.signs.use.free true
/lp group default permission set rarecandyessentials.signs.use.disposal true
/lp group default permission set rarecandyessentials.signs.use.kit true
/lp group default permission set rarecandyessentials.signs.use.warp true
/lp group default permission set rarecandyessentials.signs.use.heal true
/lp group default permission set rarecandyessentials.signs.use.repair true
/lp group default permission set rarecandyessentials.signs.use.mail true
/lp group default meta setprefix 10 "&7[Member] "
```

### vip

```text
/lp creategroup vip
/lp group vip parent add default
/lp group vip permission set rarecandyessentials.sethome.multiple.10 true
/lp group vip permission set rarecandyessentials.kits.vip true
/lp group vip permission set rarecandyessentials.hat true
/lp group vip permission set rarecandyessentials.condense true
/lp group vip permission set rarecandyessentials.command.nick true
/lp group vip permission set rarecandyessentials.nick.color true
/lp group vip permission set rarecandyessentials.chat.color true
/lp group vip permission set rarecandyessentials.msg.color true
/lp group vip permission set rarecandyessentials.anvil true
/lp group vip permission set rarecandyessentials.command.enderchest true
/lp group vip permission set rarecandyessentials.teleport.warmup.bypass true
/lp group vip permission set rarecandyessentials.keepxp true
/lp group vip meta setprefix 20 "&a[VIP] "
```

### helper and mod

```text
/lp creategroup helper
/lp group helper parent add vip
/lp group helper permission set rarecandyessentials.staffchat true
/lp group helper permission set rarecandyessentials.helpop.receive true
/lp group helper permission set rarecandyessentials.socialspy true
/lp group helper permission set rarecandyessentials.command.mute true
/lp group helper permission set rarecandyessentials.command.unmute true
/lp group helper permission set rarecandyessentials.command.kick true
/lp group helper permission set rarecandyessentials.command.history true
/lp group helper permission set rarecandyessentials.command.seen true
/lp group helper permission set rarecandyessentials.command.whois true
/lp group helper permission set rarecandyessentials.command.realname true
/lp group helper permission set rarecandyessentials.command.near true
/lp group helper permission set rarecandyessentials.playtime.others true
/lp group helper permission set rarecandyessentials.ignore.exempt true
/lp group helper permission set rarecandyessentials.afk.kickexempt true
/lp group helper meta setprefix 50 "&b[Helper] "

/lp creategroup mod
/lp group mod parent add helper
/lp group mod permission set rarecandyessentials.command.ban true
/lp group mod permission set rarecandyessentials.command.tempban true
/lp group mod permission set rarecandyessentials.command.unban true
/lp group mod permission set rarecandyessentials.command.jail true
/lp group mod permission set rarecandyessentials.command.unjail true
/lp group mod permission set rarecandyessentials.command.jails true
/lp group mod permission set rarecandyessentials.command.vanish true
/lp group mod permission set rarecandyessentials.vanish.see true
/lp group mod permission set rarecandyessentials.command.invsee true
/lp group mod permission set rarecandyessentials.staffgui true
/lp group mod permission set rarecandyessentials.back.ondeath true
/lp group mod permission set rarecandyessentials.enderchest.others true
/lp group mod permission set rarecandyessentials.command.tp true
/lp group mod permission set rarecandyessentials.command.tpo true
/lp group mod permission set rarecandyessentials.command.tphere true
/lp group mod permission set rarecandyessentials.command.tpoffline true
/lp group mod permission set rarecandyessentials.command.tppos true
/lp group mod permission set rarecandyessentials.command.top true
/lp group mod permission set rarecandyessentials.command.jump true
/lp group mod permission set rarecandyessentials.command.thru true
/lp group mod permission set rarecandyessentials.command.heal true
/lp group mod permission set rarecandyessentials.command.feed true
/lp group mod permission set rarecandyessentials.command.fly true
/lp group mod permission set rarecandyessentials.command.nightvision true
/lp group mod permission set rarecandyessentials.command.gc true
/lp group mod permission set rarecandyessentials.command.broadcast true
/lp group mod permission set rarecandyessentials.ban.exempt true
/lp group mod permission set rarecandyessentials.kick.exempt true
/lp group mod permission set rarecandyessentials.mute.exempt true
/lp group mod permission set rarecandyessentials.jail.exempt true
/lp group mod meta setprefix 70 "&9[Mod] "
```

### admin

```text
/lp creategroup admin
/lp group admin parent add mod
/lp group admin permission set rarecandyessentials.* true
/lp group admin meta setprefix 100 "&c[Admin] "
```

## Verifying Permissions Live with LuckPerms

Use LuckPerms verbose logging to confirm exact runtime resolution and negation behavior:

```text
/lp verbose on
/lp verbose filtered rarecandyessentials
/lp user <player> permission set rarecandyessentials.command.ban false
/lp user <player> permission check rarecandyessentials.command.ban
/lp verbose off
```
