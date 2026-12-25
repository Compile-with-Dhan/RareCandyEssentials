# Discord Bridge Setup Guide

`RareCandyEssentials` includes a zero-dependency pure JDK 21 Discord Gateway v10 + REST v10 + Webhook + Log4j2 console bridge configured via `config/rarecandyessentials/discord.toml`.

## Step 1: Create Your Discord Application and Bot

1. Open `https://discord.com/developers/applications` and sign in.
2. Click **New Application**, name it for your server, and create it.
3. Open the **Bot** tab on the left.
4. Click **Reset Token** (or **Copy**), and paste it into `connection.bot_token` inside `config/rarecandyessentials/discord.toml`.
5. Never share your bot token or commit `discord.toml` to a public repository.

## Step 2: Enable Privileged Gateway Intents

On the **Bot** tab, scroll to **Privileged Gateway Intents**:

1. Enable **Message Content Intent** (required; without it, Discord closes the gateway immediately with close code `4014` and the bridge halts cleanly).
2. Enable **Server Members Intent** (required if using role sync, nickname sync, or required-role checks on join).
3. Click **Save Changes**.

## Step 3: Invite the Bot to Your Server

1. Open **OAuth2 -> URL Generator**.
2. Under **Scopes**, check `bot`.
3. Under **Bot Permissions**, check:
   - Required basics: **Send Messages**, **Embed Links**, **Manage Webhooks**, **Read Message History**, **View Channels**.
   - Optional (only if enabling those features): **Manage Roles** (LuckPerms role sync), **Manage Nicknames** (nickname sync), **Ban Members** (ban sync), **Manage Channels** (channel topic updater).
4. Open the generated URL and invite the bot to your Discord server.
5. In **Server Settings -> Roles**, drag your bot's role **above** any player roles you plan to sync.

## Step 4: Copy Server, Channel, and Role IDs

1. In Discord, open **User Settings -> Advanced** and turn on **Developer Mode**.
2. Right-click your Discord server icon -> **Copy Server ID** -> paste into `connection.guild_id`.
3. Right-click your chat channel -> **Copy Channel ID** -> paste into `channels.chat_channel_id`.
4. Optional channels: copy IDs for `staff_chat_channel_id`, `console_channel_id`, `moderation_channel_id`, and `link_channel_id`.
5. If enabling `console_relay.enabled = true`, right-click your trusted admin role -> **Copy Role ID** -> add it to `console_relay.admin_role_ids`.

## Step 5: Create Optional Webhooks

For player skins/usernames in chat (or rich moderation logs):

1. Open channel settings -> **Integrations -> Webhooks -> New Webhook**.
2. Click **Copy Webhook URL**.
3. Paste into `channels.chat_webhook_url` (or `channels.moderation_webhook_url`).

## Step 6: Enable and Test

1. In `config/rarecandyessentials/config/core.toml`, set `discord = true` under `[modules]`.
2. In `config/rarecandyessentials/config/discord.toml`, set `connection.enabled = true`.
3. Restart the server (or run `/ess reload` if `discord` was already registered).
4. Run `/ess discord test` from console or OP. Every configured channel and webhook reports `[OK]` or `[FAIL]` without ever printing your bot token.
5. Run `/ess discord status` to verify gateway state is `READY`.

## Features Overview

- **Two-way chat & commands**: `!list`/`!online`, `!tps`/`!status`, and `!whois <player>` work inside `chat_channel_id` and inside `staff_chat_channel_id` when `chat_and_commands.allow_chat_commands_in_staff_channel = true` (replies go to the same channel, vanished staff stay hidden, and commands are never echoed into Minecraft chat or staff chat).
- **LuckPerms prefix/suffix formatting**: Outbound MC-to-Discord messages support `{prefix}`, `{suffix}`, `{group}`, `{player}`, `{displayname}`, and `{message}` via `mc_to_discord_bot_format`, `mc_to_discord_webhook_name_format`, and `mc_to_discord_staff_format`. Minecraft color/hex codes are stripped automatically while preserving rank brackets like `[Owner]`; webhook usernames sanitize `"discord"`/`"clyde"` and clamp to `80` chars.
- **Prefixed console commands (`[console_commands]`)**: DiscordSRV-style granular role-based command execution (RBAC) with captured output replies (e.g. `!c ess info`, or set `prefix = "!p"`). Uses fail-closed defaults (`enabled = false`, empty `role_permissions` denies all users, empty `allowed_channel_ids` allows only `staff_chat_channel_id` and `console_channel_id` and never public `chat_channel_id`). Map each Discord role ID under `[console_commands.role_permissions]` to allowed command prefixes (word-boundary matched, e.g. `["kick", "mute", "whois", "ess info"]`) or `["*"]` for full non-blocked access. `global_blocked_commands` (default `["op", "deop", "stop"]`) applies even to `"*"` roles. Output strips color codes, redacts secrets, and replies cleanly in a code block truncated to `reply_max_length` (clamped `200`-`1900`). Optional `delete_command_message` removes the invoking Discord message after execution. Legacy `allowed_role_ids` and `blocked_commands` keys are still respected on load when the new keys are empty/unset.
- **Anti-farming link rewards**: Players run `/discord link`, post the 6-char code in `link_channel_id` (works even while offline!). Rewards are tracked permanently in `rce_discord_link_rewards` (`uuid PK`, `discord_id UNIQUE`), so unlinking and relinking never grants duplicate rewards.
- **Channel topic updater**: Clamped to at least `600` seconds and skips unchanged text to respect Discord rate limits. Supports `{online}`, `{max}`, `{tps}`, `{uptime}`, and `{total_joined_server}` (unique players from `rce_users`). Refreshes shortly after Gateway `READY` and applies `offline_topic_template` on shutdown with a bounded 3-second timeout (set `offline_topic_template = ""` to disable). `{total_joined_server}` also works in `presence_template`.
- **Opt-in advanced features** (all default `false`):
  - `sync_nicknames`: Syncs linked Discord nicknames (`{player}`, `{displayname}`, `{group}`), truncated to 32 characters.
  - `sync_bans`: Mirrors `/eban` and `/eunban` to Discord guild bans for linked accounts.
  - `require_link_to_join`: Kicks unlinked players with a link code they can redeem while offline (bypass: `rarecandyessentials.discord.linkbypass`). Role checks run asynchronously off the main server thread.
- **Admin commands**: `/discord broadcast <chat|staff|channelId> <message>`, `/discord resync [player]`.

## Troubleshooting

| Close Code / Issue | Cause & Fix |
| --- | --- |
| Close code `4004` | Invalid `bot_token`. Reset and paste the current token into `discord.toml`. |
| Close code `4014` | **Message Content Intent** is disabled in Discord Developer Portal. Enable it and run `/ess discord reload`. |
| Close code `4013` | Invalid gateway intents configuration. Check Developer Portal settings. |
| REST `50001` (Missing Access) | Bot is not in that server or `channel_id` is incorrect. Re-check Developer Mode IDs and invite. |
| REST `50013` (Missing Permissions) | Grant **View Channel**, **Send Messages**, **Embed Links**, or raise the bot's role above target roles. |
| REST `10003` / `10011` | Unknown channel ID or role ID (deleted or copied from another server). |
| Console command denied | User lacks a role ID listed in `console_relay.admin_role_ids` (for raw console channel), lacks a mapped role/rule in `[console_commands.role_permissions]` (for prefixed `!c` commands), or matched `global_blocked_commands`. |
| Topic not updating | Check `topic_updater_enabled = true`, bot has **Manage Channels**, and allow up to 600s between changes. |
