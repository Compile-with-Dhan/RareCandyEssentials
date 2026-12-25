package com.rarecandy.essentials.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.rarecandy.essentials.chat.TablistService;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.service.NicknameService;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import com.rarecandy.rarecandyapi.player.PlayerUtil;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class NicknameCommands {

    private NicknameCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("nick")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_NICK))
                .then(Commands.literal("off")
                        .executes(ctx -> executeNickSelf(ctx.getSource(), "off")))
                .then(Commands.literal("reset")
                        .executes(ctx -> executeNickSelf(ctx.getSource(), "reset")))
                .then(Commands.literal("other")
                        .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_NICK_OTHERS))
                        .then(Commands.argument("player", StringArgumentType.word())
                                .suggests(CommandHelper.suggestOnlinePlayers())
                                .then(Commands.argument("name", StringArgumentType.greedyString())
                                        .executes(ctx -> executeNickOther(
                                                ctx.getSource(),
                                                StringArgumentType.getString(ctx, "name"),
                                                StringArgumentType.getString(ctx, "player")
                                        )))))
                .then(Commands.argument("name", StringArgumentType.greedyString())
                        .executes(ctx -> executeNickSmart(ctx.getSource(), StringArgumentType.getString(ctx, "name")))));

        dispatcher.register(Commands.literal("realname")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_REALNAME))
                .then(Commands.argument("query", StringArgumentType.word())
                        .executes(ctx -> executeRealname(ctx.getSource(), StringArgumentType.getString(ctx, "query")))));
    }

    private static int executeNickSmart(CommandSourceStack source, String rawInput) {
        String cleaned = NicknameService.stripSurroundingQuotes(rawInput);
        if (cleaned.isEmpty()) {
            return executeNickSelf(source, rawInput);
        }
        int spaceIdx = cleaned.indexOf(' ');
        if (spaceIdx > 0 && EssentialsPermissions.has(source, EssentialsPermissions.CMD_NICK_OTHERS)) {
            String firstToken = cleaned.substring(0, spaceIdx).trim();
            String rest = cleaned.substring(spaceIdx + 1).trim();
            if (!rest.isEmpty() && source.getServer() != null) {
                Optional<ServerPlayer> maybeTarget = PlayerUtil.resolveOnline(source.getServer(), firstToken);
                if (maybeTarget.isPresent()) {
                    ServerPlayer actor = source.getEntity() instanceof ServerPlayer sp ? sp : null;
                    boolean isOther = actor == null || !actor.getUUID().equals(maybeTarget.get().getUUID());
                    return applyNick(source, actor, maybeTarget.get(), rest, isOther);
                }
            }
        }
        return executeNickSelf(source, rawInput);
    }

    private static int executeNickSelf(CommandSourceStack source, String rawNick) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        return applyNick(source, playerOpt.get(), playerOpt.get(), rawNick, false);
    }

    private static int executeNickOther(CommandSourceStack source, String rawNick, String targetName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> targetOpt = PlayerUtil.resolveOnline(source.getServer(), targetName);
        if (targetOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.unknownPlayer(), Map.of("player", targetName))));
            return 0;
        }
        ServerPlayer actor = source.getEntity() instanceof ServerPlayer sp ? sp : null;
        return applyNick(source, actor, targetOpt.get(), rawNick, actor == null || !actor.getUUID().equals(targetOpt.get().getUUID()));
    }

    private static int applyNick(CommandSourceStack source, ServerPlayer actor, ServerPlayer target, String rawNick, boolean isOther) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        String unquoted = NicknameService.stripSurroundingQuotes(rawNick);
        if ("off".equalsIgnoreCase(unquoted) || "reset".equalsIgnoreCase(unquoted)) {
            NicknameService.setNickname(target, null);
            TablistService.refreshPlayer(target);
            if (isOther) {
                CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                        LocaleConfig.render(locale.nickResetOther(), Map.of("player", target.getGameProfile().getName()))));
            }
            CommandHelper.sendSuccess(target.createCommandSourceStack(), LocaleConfig.withPrefix(locale, locale.nickReset()));
            return 1;
        }

        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        String sanitized = actor != null
                ? NicknameService.sanitizeForPlayer(actor, unquoted)
                : NicknameService.sanitizeFormatting(unquoted, config.nicknameAllowFormatting(), true, true, true);

        Set<String> otherNames = new HashSet<>();
        MinecraftServer server = source.getServer();
        if (server != null) {
            for (ServerPlayer online : server.getPlayerList().getPlayers()) {
                if (!online.getUUID().equals(target.getUUID())) {
                    otherNames.add(online.getGameProfile().getName());
                }
            }
        }
        boolean allowImpersonate = actor == null || EssentialsPermissions.hasBypass(actor, EssentialsPermissions.NICK_IMPERSONATE);
        NicknameService.ValidationStatus status = NicknameService.validateNickname(
                sanitized,
                config.nicknameMinLength(),
                config.nicknameMaxLength(),
                config.nicknameBlacklist(),
                target.getGameProfile().getName(),
                otherNames,
                allowImpersonate
        );

        switch (status) {
            case INVALID_LENGTH -> {
                String msg = LocaleConfig.render(locale.nickInvalidLength(), Map.of(
                        "min", String.valueOf(config.nicknameMinLength()),
                        "max", String.valueOf(config.nicknameMaxLength())
                ));
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, msg));
                return 0;
            }
            case INVALID_CHARS -> {
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                        "&cNickname may only contain letters, numbers, spaces, underscores, and hyphens."));
                return 0;
            }
            case BLACKLISTED -> {
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, locale.nickBlacklisted()));
                return 0;
            }
            case IMPERSONATION -> {
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, locale.nickImpersonation()));
                return 0;
            }
            case OK -> {
                NicknameService.setNickname(target, sanitized);
                TablistService.refreshPlayer(target);
                if (isOther) {
                    CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                            LocaleConfig.render(locale.nickSetOther(), Map.of(
                                    "player", target.getGameProfile().getName(),
                                    "nick", sanitized
                            ))));
                }
                CommandHelper.sendSuccess(target.createCommandSourceStack(), LocaleConfig.withPrefix(locale,
                        LocaleConfig.render(locale.nickSet(), Map.of("nick", sanitized))));
                return 1;
            }
        }
        return 0;
    }

    private static int executeRealname(CommandSourceStack source, String query) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        CommandHelper.sendSuccess(source, LocaleConfig.render(locale.realnameHeader(), Map.of("query", query)));
        int matches = 0;
        for (ServerPlayer online : source.getServer().getPlayerList().getPlayers()) {
            String real = online.getGameProfile().getName();
            String nick = NicknameService.getNickname(online.getUUID()).orElse(real);
            if (NicknameService.matchesRealname(query, real, nick)) {
                CommandHelper.sendSuccess(source, LocaleConfig.render(locale.realnameEntry(), Map.of(
                        "nick", nick,
                        "realname", real
                )));
                matches++;
            }
        }
        if (matches == 0) {
            CommandHelper.sendSuccess(source, LocaleConfig.render(locale.realnameEmpty(), Map.of("query", query)));
        }
        return 1;
    }
}
