package com.rarecandy.essentials.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.logging.LogUtils;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.service.EconomyService;
import com.rarecandy.essentials.service.IgnoreService;
import com.rarecandy.essentials.util.PlayerLookupService;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import com.rarecandy.rarecandyapi.scheduler.Scheduler;
import com.rarecandy.rarecandyapi.util.TimeUtil;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class EconomyCommands {

    private static final Logger LOGGER = LogUtils.getLogger();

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
                    .executes(ctx -> executeBaltop(ctx.getSource(), 1, null, false))
                    .then(Commands.literal("refresh")
                            .requires(EssentialsPermissions.require(EssentialsPermissions.ADMIN))
                            .executes(ctx -> executeBaltop(ctx.getSource(), 1, null, true)))
                    .then(Commands.argument("page", IntegerArgumentType.integer(1, 500))
                            .executes(ctx -> executeBaltop(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "page"), null, false))
                            .then(Commands.argument("currency", StringArgumentType.word())
                                    .executes(ctx -> executeBaltop(ctx.getSource(),
                                            IntegerArgumentType.getInteger(ctx, "page"),
                                            StringArgumentType.getString(ctx, "currency"),
                                            false)))));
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
        PlayerLookupService.LookupResult lookup = PlayerLookupService.resolve(source.getServer(), targetName);
        if (lookup.isAmbiguous()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(
                    locale.player_lookup_ambiguous(),
                    Map.of("input", targetName, "matches", PlayerLookupService.formatMatches(lookup.ambiguousMatches())))));
            return 0;
        }
        if (!lookup.isFound()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.player_never_joined(), Map.of("player", targetName))));
            return 0;
        }
        BigDecimal bal = EconomyService.getBalance(lookup.uuid(), currency);
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.balanceOther(), Map.of(
                "player", lookup.name(),
                "balance", EconomyService.format(currency, bal)
        ))));
        return 1;
    }

    private static int executeBaltop(CommandSourceStack source, int requestedPage, String currency, boolean forceRefresh) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        int perPage = EssentialsConfig.get().baltopEntriesPerPage();
        UUID viewerUuid = source.getPlayer() != null ? source.getPlayer().getUUID() : null;
        EconomyService.getOrRefreshBaltopAsync(source.getServer(), currency, forceRefresh).whenComplete((snap, error) -> Scheduler.sync(() -> {
            if (error != null || snap == null) {
                LOGGER.error("[RareCandyEssentials] /baltop failed: {}", error != null ? error.getMessage() : "null snapshot");
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cFailed to compute balance leaderboard."));
                return;
            }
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
        PlayerLookupService.LookupResult lookup = PlayerLookupService.resolve(source.getServer(), targetName);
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
        if (!config.allowOfflinePay() && !lookup.isOnline()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.unknownPlayer(), Map.of("player", lookup.name()))));
            return 0;
        }
        UUID targetUuid = lookup.uuid();
        String resolvedTargetName = lookup.name();
        if (sender.getUUID().equals(targetUuid)) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, locale.paySelf()));
            return 0;
        }
        if (IgnoreService.isIgnoring(targetUuid, sender.getUUID())) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.ignoreBlocked(), Map.of("player", resolvedTargetName))));
            return 0;
        }
        EconomyService.EconomyPrefs targetPrefs = EconomyService.getPrefs(targetUuid);
        if (!targetPrefs.payToggle() && !EssentialsPermissions.hasBypass(sender, EssentialsPermissions.PAYTOGGLE_BYPASS)) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.payTargetToggled(), Map.of("player", resolvedTargetName))));
            return 0;
        }
        EconomyService.EconomyPrefs senderPrefs = EconomyService.getPrefs(sender.getUUID());
        BigDecimal threshold = EconomyService.parseConfigDecimal(config.payConfirmThreshold(), new BigDecimal("10000"));
        String resolvedCurrency = EconomyService.resolveCurrency(currency);
        if (EconomyService.needsPayConfirmation(senderPrefs.payConfirm(), amount, threshold)
                && !EconomyService.checkOrStageConfirmation(sender.getUUID(), targetUuid, resolvedCurrency, amount, System.currentTimeMillis())) {
            CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.payConfirmRequired(), Map.of(
                    "player", resolvedTargetName,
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
                "player", resolvedTargetName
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
}
