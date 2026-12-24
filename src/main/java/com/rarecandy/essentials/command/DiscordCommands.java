package com.rarecandy.essentials.command;

import com.mojang.brigadier.CommandDispatcher;
import com.rarecandy.essentials.config.DiscordConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.discord.DiscordBridgeService;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.storage.EssentialsDatabase;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.Optional;

public final class DiscordCommands {

    private DiscordCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("discord")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_DISCORD))
                .executes(ctx -> showStatus(ctx.getSource()))
                .then(Commands.literal("status")
                        .executes(ctx -> showStatus(ctx.getSource())))
                .then(Commands.literal("link")
                        .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_DISCORD_LINK))
                        .executes(ctx -> startLink(ctx.getSource())))
                .then(Commands.literal("unlink")
                        .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_DISCORD_LINK))
                        .executes(ctx -> unlinkAccount(ctx.getSource()))));
    }

    private static int showStatus(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        if (!DiscordBridgeService.isBridgeEnabled()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, locale.discordDisabled()));
            return 0;
        }
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayer(source);
        if (playerOpt.isEmpty()) {
            DiscordBridgeService.StatusSnapshot s = DiscordBridgeService.getStatusSnapshot();
            CommandHelper.sendSuccess(source, locale.discordStatusHeader());
            CommandHelper.sendSuccess(source, "&7Gateway: &f" + s.gatewayState() + " &7| Linked: &f" + s.linkedCount());
            return 1;
        }
        ServerPlayer player = playerOpt.get();
        Optional<EssentialsDatabase.DiscordLinkRow> linkOpt = DiscordBridgeService.getLink(player.getUUID());
        if (linkOpt.isEmpty()) {
            CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, locale.discordNotLinked()));
        } else {
            EssentialsDatabase.DiscordLinkRow link = linkOpt.get();
            CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.discordAlreadyLinked(), Map.of(
                            "tag", link.discordTag(),
                            "id", link.discordId()
                    ))));
        }
        return 1;
    }

    private static int startLink(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        if (!DiscordBridgeService.isBridgeEnabled()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, locale.discordDisabled()));
            return 0;
        }
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(
                source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer player = playerOpt.get();
        Optional<EssentialsDatabase.DiscordLinkRow> existing = DiscordBridgeService.getLink(player.getUUID());
        if (existing.isPresent()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.discordAlreadyLinked(), Map.of(
                            "tag", existing.get().discordTag(),
                            "id", existing.get().discordId()
                    ))));
            return 0;
        }
        String code = DiscordBridgeService.createLinkCode(player.getUUID(), player.getGameProfile().getName(), System.currentTimeMillis());
        int expireSec = DiscordConfig.get().linkCodeExpireSeconds();
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.discordLinkCodeCreated(), Map.of(
                        "code", code,
                        "seconds", String.valueOf(expireSec)
                ))));
        return 1;
    }

    private static int unlinkAccount(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(
                source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer player = playerOpt.get();
        if (!DiscordBridgeService.unlink(player.getUUID())) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, locale.discordNotLinked()));
            return 0;
        }
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, locale.discordUnlinked()));
        return 1;
    }
}
