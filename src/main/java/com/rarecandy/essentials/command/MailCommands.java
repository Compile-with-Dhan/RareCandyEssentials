package com.rarecandy.essentials.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.config.TextFileStore;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.service.HomeService;
import com.rarecandy.essentials.service.MailService;
import com.rarecandy.essentials.storage.EssentialsDatabase;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import com.rarecandy.rarecandyapi.database.DatabaseManager;
import com.rarecandy.rarecandyapi.scheduler.Scheduler;
import com.rarecandy.rarecandyapi.util.TimeUtil;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class MailCommands {

    private MailCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("mail")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_MAIL))
                .then(Commands.literal("send")
                        .then(Commands.argument("player", StringArgumentType.word())
                                .suggests(CommandHelper.suggestOnlinePlayers())
                                .then(Commands.argument("message", StringArgumentType.greedyString())
                                        .executes(ctx -> executeSend(
                                                ctx.getSource(),
                                                StringArgumentType.getString(ctx, "player"),
                                                StringArgumentType.getString(ctx, "message")
                                        )))))
                .then(Commands.literal("read")
                        .executes(ctx -> executeRead(ctx.getSource(), 1))
                        .then(Commands.argument("page", IntegerArgumentType.integer(1))
                                .executes(ctx -> executeRead(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "page")))))
                .then(Commands.literal("clear")
                        .executes(ctx -> executeClear(ctx.getSource())))
                .then(Commands.literal("sendall")
                        .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_MAIL_SENDALL))
                        .then(Commands.argument("message", StringArgumentType.greedyString())
                                .executes(ctx -> executeSendAll(ctx.getSource(), StringArgumentType.getString(ctx, "message"))))));
    }

    private static int executeSend(CommandSourceStack source, String targetName, String message) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        ServerPlayer sender = source.getEntity() instanceof ServerPlayer sp ? sp : null;
        UUID senderUuid = sender != null ? sender.getUUID() : null;
        String senderName = sender != null ? sender.getGameProfile().getName() : "Console";
        boolean ignoreExempt = sender == null || EssentialsPermissions.hasBypass(sender, EssentialsPermissions.IGNORE_EXEMPT);

        Optional<UUID> targetUuidOpt = HomeService.resolvePlayerUuid(source.getServer(), targetName);
        if (targetUuidOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.unknownPlayer(), Map.of("player", targetName))));
            return 0;
        }
        UUID targetUuid = targetUuidOpt.get();

        DatabaseManager.supplyAsyncDbTask(
                () -> MailService.sendMailSync(targetUuid, senderUuid, senderName, message, ignoreExempt),
                MailService.SendStatus.DB_UNAVAILABLE
        ).thenAccept(status -> Scheduler.sync(() -> {
            LocaleConfig.LocaleSnapshot l = LocaleConfig.get();
            EssentialsConfig.ConfigSnapshot c = EssentialsConfig.get();
            switch (status) {
                case SENT -> CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(l,
                        LocaleConfig.render(l.mailSent(), Map.of("player", targetName))));
                case TOO_LONG -> CommandHelper.sendError(source, LocaleConfig.withPrefix(l,
                        LocaleConfig.render(l.mailTooLong(), Map.of("max", String.valueOf(c.mailMaxLength())))));
                case INBOX_FULL -> CommandHelper.sendError(source, LocaleConfig.withPrefix(l,
                        LocaleConfig.render(l.mailInboxFull(), Map.of(
                                "player", targetName,
                                "max", String.valueOf(c.mailMaxInboxPerPlayer())
                        ))));
                case IGNORED -> CommandHelper.sendError(source, LocaleConfig.withPrefix(l,
                        LocaleConfig.render(l.ignoreBlocked(), Map.of("player", targetName))));
                case DB_UNAVAILABLE -> CommandHelper.sendError(source, LocaleConfig.withPrefix(l,
                        "&cMail storage is currently unavailable."));
            }
        }));
        return 1;
    }

    private static int executeRead(CommandSourceStack source, int requestedPage) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer player = playerOpt.get();
        UUID uuid = player.getUUID();
        long now = System.currentTimeMillis();

        DatabaseManager.supplyAsyncDbTask(() -> {
            List<EssentialsDatabase.MailRecord> items = EssentialsDatabase.loadMailSync(uuid);
            if (!items.isEmpty()) {
                EssentialsDatabase.markMailReadSync(uuid, now);
                MailService.setCachedUnreadCount(uuid, 0);
            }
            return items;
        }, List.<EssentialsDatabase.MailRecord>of()).thenAccept(items -> Scheduler.sync(() -> {
            if (player.hasDisconnected()) {
                return;
            }
            LocaleConfig.LocaleSnapshot l = LocaleConfig.get();
            if (items.isEmpty()) {
                CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(l, l.mailEmpty()));
                return;
            }
            TextFileStore.PageResult<EssentialsDatabase.MailRecord> page = TextFileStore.paginate(items, requestedPage, 6);
            CommandHelper.sendSuccess(source, LocaleConfig.render(l.mailHeader(), Map.of(
                    "page", String.valueOf(page.page()),
                    "pages", String.valueOf(page.totalPages())
            )));
            for (EssentialsDatabase.MailRecord mail : page.items()) {
                String age = TimeUtil.formatCompact(Math.max(0L, now - mail.createdAtMs()));
                CommandHelper.sendSuccess(source, LocaleConfig.render(l.mailEntry(), Map.of(
                        "age", age,
                        "sender", mail.senderName(),
                        "message", mail.message()
                )));
            }
        }));
        return 1;
    }

    private static int executeClear(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        UUID uuid = playerOpt.get().getUUID();
        DatabaseManager.supplyAsyncDbTask(() -> {
                    int cleared = EssentialsDatabase.clearMailSync(uuid);
                    MailService.setCachedUnreadCount(uuid, 0);
                    return cleared;
                }, 0)
                .thenAccept(count -> Scheduler.sync(() -> {
                    LocaleConfig.LocaleSnapshot l = LocaleConfig.get();
                    CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(l,
                            LocaleConfig.render(l.mailCleared(), Map.of("count", String.valueOf(count)))));
                }));
        return 1;
    }

    private static int executeSendAll(CommandSourceStack source, String message) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        if (message.length() > EssentialsConfig.get().mailMaxLength()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.mailTooLong(), Map.of("max", String.valueOf(EssentialsConfig.get().mailMaxLength())))));
            return 0;
        }
        ServerPlayer sender = source.getEntity() instanceof ServerPlayer sp ? sp : null;
        UUID senderUuid = sender != null ? sender.getUUID() : null;
        String senderName = sender != null ? sender.getGameProfile().getName() : "Console";
        MailService.sendAllMailAsync(senderUuid, senderName, message)
                .thenAccept(count -> Scheduler.sync(() -> {
                    LocaleConfig.LocaleSnapshot l = LocaleConfig.get();
                    CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(l,
                            LocaleConfig.render(l.mailSendAll(), Map.of("count", String.valueOf(count)))));
                }));
        return 1;
    }
}
