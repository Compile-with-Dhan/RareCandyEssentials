package com.rarecandy.essentials.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.service.HomeService;
import com.rarecandy.essentials.service.IgnoreService;
import com.rarecandy.essentials.service.MessagingService;
import com.rarecandy.essentials.service.VanishService;
import com.rarecandy.essentials.util.PlayerLookupService;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import com.rarecandy.rarecandyapi.player.PlayerUtil;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class MessagingCommands {

    private MessagingCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(buildMsgTree("emsg", EssentialsPermissions.CMD_MSG));
        dispatcher.register(buildMsgTree("etell", EssentialsPermissions.CMD_TELL));
        dispatcher.register(buildMsgTree("ewhisper", EssentialsPermissions.CMD_MSG));
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        if (config.overrideVanillaMessaging()) {
            dispatcher.register(buildMsgTree("msg", EssentialsPermissions.CMD_MSG));
            dispatcher.register(buildMsgTree("m", EssentialsPermissions.CMD_MSG));
            dispatcher.register(buildMsgTree("w", EssentialsPermissions.CMD_MSG));
        }
        if (config.overrideVanillaMessaging() || config.overrideVanillaTell()) {
            dispatcher.register(buildMsgTree("tell", EssentialsPermissions.CMD_TELL));
        }

        dispatcher.register(buildReplyTree("r"));
        dispatcher.register(buildReplyTree("reply"));

        dispatcher.register(Commands.literal("msgtoggle")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_MSGTOGGLE))
                .executes(ctx -> executeMsgToggle(ctx.getSource())));

        dispatcher.register(Commands.literal("ignore")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_IGNORE))
                .executes(ctx -> executeIgnoreList(ctx.getSource()))
                .then(Commands.literal("list")
                        .executes(ctx -> executeIgnoreList(ctx.getSource())))
                .then(Commands.argument("player", StringArgumentType.word())
                        .suggests(CommandHelper.suggestOnlinePlayers())
                        .executes(ctx -> executeIgnoreToggle(ctx.getSource(), StringArgumentType.getString(ctx, "player")))));

        dispatcher.register(Commands.literal("socialspy")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_SOCIALSPY))
                .executes(ctx -> executeSocialSpy(ctx.getSource())));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildMsgTree(String literal, String permission) {
        return Commands.literal(literal)
                .requires(src -> EssentialsPermissions.has(src, permission)
                        || EssentialsPermissions.has(src, EssentialsPermissions.CMD_MSG))
                .then(Commands.argument("player", StringArgumentType.word())
                        .suggests(CommandHelper.suggestOnlinePlayers())
                        .then(Commands.argument("message", StringArgumentType.greedyString())
                                .executes(ctx -> executeMsg(
                                        ctx.getSource(),
                                        StringArgumentType.getString(ctx, "player"),
                                        StringArgumentType.getString(ctx, "message")
                                ))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildReplyTree(String literal) {
        return Commands.literal(literal)
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_REPLY))
                .then(Commands.argument("message", StringArgumentType.greedyString())
                        .executes(ctx -> executeReply(ctx.getSource(), StringArgumentType.getString(ctx, "message"))));
    }

    private static int executeMsg(CommandSourceStack source, String targetName, String message) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        PlayerLookupService.LookupResult lookup = PlayerLookupService.resolveOnlineOnly(source.getServer(), targetName);
        if (lookup.isAmbiguous()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(
                    locale.player_lookup_ambiguous(),
                    Map.of("input", targetName, "matches", PlayerLookupService.formatMatches(lookup.ambiguousMatches())))));
            return 0;
        }
        if (lookup.isNeverJoined()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.player_never_joined(), Map.of("player", targetName))));
            return 0;
        }
        ServerPlayer target = lookup.isOnline() ? source.getServer().getPlayerList().getPlayer(lookup.uuid()) : null;
        if (target == null || !VanishService.canViewerSee(
                source.getEntity() instanceof ServerPlayer sp ? sp : null,
                target
        )) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.unknownPlayer(), Map.of("player", lookup.name()))));
            return 0;
        }
        return MessagingService.sendPrivateMessage(source, target, message);
    }

    private static int executeReply(CommandSourceStack source, String message) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> senderOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (senderOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer sender = senderOpt.get();
        Optional<UUID> partnerIdOpt = MessagingService.getReplyPartner(sender.getUUID());
        if (partnerIdOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, locale.msgReplyEmpty()));
            return 0;
        }
        Optional<ServerPlayer> targetOpt = PlayerUtil.resolveOnline(source.getServer(), partnerIdOpt.get());
        if (targetOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, locale.msgReplyEmpty()));
            return 0;
        }
        return MessagingService.sendPrivateMessage(source, targetOpt.get(), message);
    }

    private static int executeMsgToggle(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        boolean blocked = MessagingService.toggleMsg(playerOpt.get().getUUID());
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                blocked ? locale.msgToggleOn() : locale.msgToggleOff()));
        return 1;
    }

    private static int executeIgnoreToggle(CommandSourceStack source, String targetName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer player = playerOpt.get();
        Optional<UUID> targetUuidOpt = HomeService.resolvePlayerUuid(source.getServer(), targetName);
        if (targetUuidOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.unknownPlayer(), Map.of("player", targetName))));
            return 0;
        }
        UUID targetUuid = targetUuidOpt.get();
        if (player.getUUID().equals(targetUuid)) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, locale.ignoreSelf()));
            return 0;
        }
        Optional<ServerPlayer> onlineTarget = PlayerUtil.resolveOnline(source.getServer(), targetUuid);
        if (onlineTarget.isPresent() && EssentialsPermissions.hasBypass(onlineTarget.get(), EssentialsPermissions.IGNORE_EXEMPT)) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.ignoreExempt(), Map.of("player", targetName))));
            return 0;
        }
        boolean added = IgnoreService.toggleIgnore(player.getUUID(), targetUuid);
        String msg = LocaleConfig.render(added ? locale.ignoreAdded() : locale.ignoreRemoved(), Map.of("player", targetName));
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, msg));
        return 1;
    }

    private static int executeIgnoreList(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        Set<UUID> ignored = IgnoreService.getIgnoredIds(playerOpt.get().getUUID());
        CommandHelper.sendSuccess(source, LocaleConfig.render(locale.ignoreListHeader(), Map.of("count", String.valueOf(ignored.size()))));
        if (ignored.isEmpty()) {
            CommandHelper.sendSuccess(source, locale.ignoreListEmpty());
            return 1;
        }
        MinecraftServer server = source.getServer();
        List<String> names = new ArrayList<>();
        for (UUID id : ignored) {
            String name = server.getProfileCache() != null
                    ? server.getProfileCache().get(id).map(p -> p.getName()).orElse(id.toString())
                    : id.toString();
            names.add(name);
        }
        CommandHelper.sendSuccess(source, "&7" + String.join(", ", names));
        return 1;
    }

    private static int executeSocialSpy(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        boolean enabled = MessagingService.toggleSocialSpy(playerOpt.get().getUUID());
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                enabled ? locale.socialSpyOn() : locale.socialSpyOff()));
        return 1;
    }
}
