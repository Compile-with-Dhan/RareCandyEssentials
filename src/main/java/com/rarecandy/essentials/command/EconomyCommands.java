package com.rarecandy.essentials.command;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.service.EconomyService;
import com.rarecandy.essentials.service.IgnoreService;
import com.rarecandy.essentials.storage.EssentialsDatabase;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import com.rarecandy.rarecandyapi.scheduler.Scheduler;
import com.rarecandy.rarecandyapi.util.TimeUtil;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class EconomyCommands {

    private EconomyCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        for (String alias : List.of("balance", "bal", "money")) {
            dispatcher.register(Commands.literal(alias)
                    .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_BALANCE))
                    .executes(ctx -> executeBalance(ctx.getSource(), null, null))
                    .then(Commands.argument("player", StringArgumentType.word())
                            .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_BALANCE_OTHERS))
                            .suggests(CommandHelper.suggestOnlinePlayers())
                            .executes(ctx -> executeBalance(ctx.getSource(), StringArgumentType.getString(ctx, "player"), null))
                            .then(Commands.argument("currency", StringArgumentType.word())
                                    .executes(ctx -> executeBalance(ctx.getSource(),
                                            StringArgumentType.getString(ctx, "player"),
                                            StringArgumentType.getString(ctx, "currency"))))));
        }

        for (String alias : List.of("balancetop", "baltop")) {
            dispatcher.register(Commands.literal(alias)
                    .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_BALANCETOP))
                    .executes(ctx -> executeBaltop(ctx.getSource(), 1, null))
                    .then(Commands.argument("page", IntegerArgumentType.integer(1, 500))
                            .executes(ctx -> executeBaltop(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "page"), null))
                            .then(Commands.argument("currency", StringArgumentType.word())
                                    .executes(ctx -> executeBaltop(ctx.getSource(),
                                            IntegerArgumentType.getInteger(ctx, "page"),
                                            StringArgumentType.getString(ctx, "currency"))))));
        }

        dispatcher.register(Commands.literal("pay")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_PAY))
                .then(Commands.argument("player", StringArgumentType.word())
                        .suggests(CommandHelper.suggestOnlinePlayers())
                        .then(Commands.argument("amount", StringArgumentType.word())
                                .executes(ctx -> executePay(ctx.getSource(),
                                        StringArgumentType.getString(ctx, "player"),
                                        StringArgumentType.getString(ctx, "amount"),
                                        null))
                                .then(Commands.argument("currency", StringArgumentType.word())
                                        .executes(ctx -> executePay(ctx.getSource(),
                                                StringArgumentType.getString(ctx, "player"),
                                                StringArgumentType.getString(ctx, "amount"),
                                                StringArgumentType.getString(ctx, "currency")))))));

        dispatcher.register(Commands.literal("paytoggle")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_PAYTOGGLE))
                .executes(ctx -> {
                    LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
                    Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(ctx.getSource(), LocaleConfig.withPrefix(locale, locale.playerOnly()));
                    if (playerOpt.isEmpty()) {
                        return 0;
                    }
                    boolean enabled = EconomyService.togglePayToggle(playerOpt.get().getUUID());
                    CommandHelper.sendSuccess(ctx.getSource(), LocaleConfig.withPrefix(locale,
                            LocaleConfig.render(locale.payToggleUpdated(), Map.of("state", enabled ? "enabled" : "disabled"))));
                    return 1;
                }));

        dispatcher.register(Commands.literal("payconfirmtoggle")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_PAYCONFIRMTOGGLE))
                .executes(ctx -> {
                    LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
                    Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(ctx.getSource(), LocaleConfig.withPrefix(locale, locale.playerOnly()));
                    if (playerOpt.isEmpty()) {
                        return 0;
                    }
                    boolean enabled = EconomyService.togglePayConfirm(playerOpt.get().getUUID());
                    CommandHelper.sendSuccess(ctx.getSource(), LocaleConfig.withPrefix(locale,
                            LocaleConfig.render(locale.payConfirmUpdated(), Map.of("state", enabled ? "enabled" : "disabled"))));
                    return 1;
                }));
    }

    private static int executeBalance(CommandSourceStack source, String targetName, String currency) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        if (targetName == null) {
            Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
            if (playerOpt.isEmpty()) {
                return 0;
            }
            BigDecimal bal = EconomyService.getBalance(playerOpt.get().getUUID(), currency);
            CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.balanceSelf(), Map.of("balance", EconomyService.format(currency, bal)))));
            return 1;
        }
        Optional<UUID> uuidOpt = resolveTargetUuid(source.getServer(), targetName);
        if (uuidOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.unknownPlayer(), Map.of("player", targetName))));
            return 0;
        }
        BigDecimal bal = EconomyService.getBalance(uuidOpt.get(), currency);
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.balanceOther(), Map.of(
                "player", targetName,
                "balance", EconomyService.format(currency, bal)
        ))));
        return 1;
    }

    private static int executeBaltop(CommandSourceStack source, int requestedPage, String currency) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        int perPage = EssentialsConfig.get().baltopEntriesPerPage();
        UUID viewerUuid = source.getPlayer() != null ? source.getPlayer().getUUID() : null;
        EconomyService.getOrRefreshBaltopAsync(source.getServer(), currency).thenAccept(snap -> Scheduler.sync(() -> {
            if (snap.entries().isEmpty()) {
                CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, locale.baltopEmpty()));
                return;
            }
            int pages = Math.max(1, (int) Math.ceil(snap.entries().size() / (double) perPage));
            int page = Math.max(1, Math.min(pages, requestedPage));
            int start = (page - 1) * perPage;
            int end = Math.min(snap.entries().size(), start + perPage);
            CommandHelper.sendSuccess(source, LocaleConfig.render(locale.baltopHeader(), Map.of(
                    "page", String.valueOf(page),
                    "pages", String.valueOf(pages),
                    "total", EconomyService.format(snap.currency(), snap.totalWealth())
            )));
            for (int i = start; i < end; i++) {
                EconomyService.BaltopEntry entry = snap.entries().get(i);
                CommandHelper.sendSuccess(source, LocaleConfig.render(locale.baltopEntry(), Map.of(
                        "rank", String.valueOf(entry.rank()),
                        "player", entry.name(),
                        "balance", EconomyService.format(snap.currency(), entry.balance())
                )));
            }
            if (viewerUuid != null) {
                for (EconomyService.BaltopEntry entry : snap.entries()) {
                    if (entry.uuid().equals(viewerUuid)) {
                        CommandHelper.sendSuccess(source, LocaleConfig.render(locale.baltopFooter(), Map.of(
                                "rank", String.valueOf(entry.rank())
                        )));
                        break;
                    }
                }
            }
        }));
        return 1;
    }

    private static int executePay(CommandSourceStack source, String targetName, String rawAmount, String currency) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        Optional<ServerPlayer> senderOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (senderOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer sender = senderOpt.get();
        Optional<BigDecimal> amountOpt = EconomyService.parseAmount(rawAmount);
        if (amountOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.payInvalidAmount(), Map.of("input", rawAmount))));
            return 0;
        }
        BigDecimal amount = amountOpt.get();
        BigDecimal min = EconomyService.parseConfigDecimal(config.minPayAmount(), new BigDecimal("0.01"));
        BigDecimal max = EconomyService.parseConfigDecimal(config.maxPayAmount(), new BigDecimal("1000000000"));
        if (!EconomyService.isWithinPayBounds(amount, min, max)) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.payOutOfBounds(), Map.of(
                    "min", EconomyService.format(currency, min),
                    "max", EconomyService.format(currency, max)
            ))));
            return 0;
        }
        Optional<UUID> targetUuidOpt = config.allowOfflinePay()
                ? resolveTargetUuid(source.getServer(), targetName)
                : Optional.ofNullable(source.getServer().getPlayerList().getPlayerByName(targetName)).map(ServerPlayer::getUUID);
        if (targetUuidOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.unknownPlayer(), Map.of("player", targetName))));
            return 0;
        }
        UUID targetUuid = targetUuidOpt.get();
        if (sender.getUUID().equals(targetUuid)) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, locale.paySelf()));
            return 0;
        }
        if (IgnoreService.isIgnoring(targetUuid, sender.getUUID())) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.ignoreBlocked(), Map.of("player", targetName))));
            return 0;
        }
        EconomyService.EconomyPrefs targetPrefs = EconomyService.getPrefs(targetUuid);
        if (!targetPrefs.payToggle() && !EssentialsPermissions.hasBypass(sender, EssentialsPermissions.PAYTOGGLE_BYPASS)) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.payTargetToggled(), Map.of("player", targetName))));
            return 0;
        }
        EconomyService.EconomyPrefs senderPrefs = EconomyService.getPrefs(sender.getUUID());
        BigDecimal threshold = EconomyService.parseConfigDecimal(config.payConfirmThreshold(), new BigDecimal("10000"));
        String resolvedCurrency = EconomyService.resolveCurrency(currency);
        if (EconomyService.needsPayConfirmation(senderPrefs.payConfirm(), amount, threshold)
                && !EconomyService.checkOrStageConfirmation(sender.getUUID(), targetUuid, resolvedCurrency, amount, System.currentTimeMillis())) {
            CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.payConfirmRequired(), Map.of(
                    "player", targetName,
                    "amount", amount.stripTrailingZeros().toPlainString()
            ))));
            return 1;
        }
        long cd = EconomyService.checkAndApplyPayCooldown(sender.getUUID());
        if (cd > 0L) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.utilityCooldown(), Map.of("remaining", TimeUtil.formatDuration(cd)))));
            return 0;
        }
        if (!EconomyService.hasBalance(sender.getUUID(), resolvedCurrency, amount)) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.payInsufficient(), Map.of("amount", EconomyService.format(resolvedCurrency, amount)))));
            return 0;
        }
        if (!EconomyService.transferTransactional(sender.getUUID(), targetUuid, resolvedCurrency, amount)) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.payRefunded(), Map.of("amount", EconomyService.format(resolvedCurrency, amount)))));
            return 0;
        }
        String formatted = EconomyService.format(resolvedCurrency, amount);
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.paySent(), Map.of(
                "amount", formatted,
                "player", targetName
        ))));
        ServerPlayer targetOnline = source.getServer().getPlayerList().getPlayer(targetUuid);
        if (targetOnline != null) {
            CommandHelper.sendSuccess(targetOnline.createCommandSourceStack(), LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.payReceived(), Map.of(
                            "amount", formatted,
                            "player", sender.getGameProfile().getName()
                    ))));
        }
        return 1;
    }

    private static Optional<UUID> resolveTargetUuid(MinecraftServer server, String name) {
        if (server == null || name == null || name.isBlank()) {
            return Optional.empty();
        }
        ServerPlayer online = server.getPlayerList().getPlayerByName(name);
        if (online != null) {
            return Optional.of(online.getUUID());
        }
        if (server.getProfileCache() != null) {
            Optional<GameProfile> cached = server.getProfileCache().get(name);
            if (cached.isPresent()) {
                return Optional.of(cached.get().getId());
            }
        }
        return EssentialsDatabase.findUserUuidByNameSync(name);
    }
}
