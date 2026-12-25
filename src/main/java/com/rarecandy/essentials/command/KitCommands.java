package com.rarecandy.essentials.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.kits.KitCategory;
import com.rarecandy.essentials.kits.KitDefinition;
import com.rarecandy.essentials.kits.KitItemSerializer;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.service.KitService;
import com.rarecandy.essentials.storage.EssentialsDatabase;
import com.rarecandy.essentials.ui.KitCategoryGui;
import com.rarecandy.essentials.ui.KitEditorGui;
import com.rarecandy.essentials.ui.KitListGui;
import com.rarecandy.essentials.ui.KitPreviewGui;
import com.rarecandy.essentials.util.PlayerLookupService;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import com.rarecandy.rarecandyapi.economy.EconomyHelper;
import com.rarecandy.rarecandyapi.util.TimeUtil;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;

public final class KitCommands {

    private static final SuggestionProvider<CommandSourceStack> SUGGEST_KITS = (ctx, builder) -> {
        for (String key : KitService.snapshotDefinitions().keySet()) {
            builder.suggest(key);
        }
        return builder.buildFuture();
    };

    private static final SuggestionProvider<CommandSourceStack> SUGGEST_CATEGORIES = (ctx, builder) -> {
        for (KitCategory cat : KitService.listCategoriesSorted()) {
            builder.suggest(cat.id());
        }
        return builder.buildFuture();
    };

    private static final SuggestionProvider<CommandSourceStack> SUGGEST_RESET_TARGET = (ctx, builder) -> {
        builder.suggest("all");
        for (String key : KitService.snapshotDefinitions().keySet()) {
            builder.suggest(key);
        }
        return builder.buildFuture();
    };

    private static final SuggestionProvider<CommandSourceStack> SUGGEST_CURRENCIES = (ctx, builder) -> {
        for (String key : EconomyHelper.getAvailableCurrencies()) {
            builder.suggest(key);
        }
        builder.suggest(KitService.getSettings().defaultCurrency());
        return builder.buildFuture();
    };

    private KitCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("kit")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_KIT))
                .executes(ctx -> executeCategoryOrList(ctx.getSource(), false))
                .then(Commands.literal("preview")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .suggests(SUGGEST_KITS)
                                .executes(ctx -> executePreview(ctx.getSource(), StringArgumentType.getString(ctx, "name")))))
                .then(Commands.literal("create")
                        .requires(EssentialsPermissions.require(EssentialsPermissions.KIT_ADMIN))
                        .then(Commands.argument("id", StringArgumentType.word())
                                .executes(ctx -> executeAdminCreate(ctx.getSource(),
                                        StringArgumentType.getString(ctx, "id"), "starter"))
                                .then(Commands.argument("category", StringArgumentType.word())
                                        .suggests(SUGGEST_CATEGORIES)
                                        .executes(ctx -> executeAdminCreate(ctx.getSource(),
                                                StringArgumentType.getString(ctx, "id"),
                                                StringArgumentType.getString(ctx, "category"))))))
                .then(Commands.literal("setitems")
                        .requires(EssentialsPermissions.require(EssentialsPermissions.KIT_ADMIN))
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests(SUGGEST_KITS)
                                .executes(ctx -> executeSetItems(ctx.getSource(), StringArgumentType.getString(ctx, "id")))))
                .then(Commands.literal("setcategory")
                        .requires(EssentialsPermissions.require(EssentialsPermissions.KIT_ADMIN))
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests(SUGGEST_KITS)
                                .then(Commands.argument("category", StringArgumentType.word())
                                        .suggests(SUGGEST_CATEGORIES)
                                        .executes(ctx -> executeSetCategory(ctx.getSource(),
                                                StringArgumentType.getString(ctx, "id"),
                                                StringArgumentType.getString(ctx, "category"))))))
                .then(Commands.literal("setcooldown")
                        .requires(EssentialsPermissions.require(EssentialsPermissions.KIT_ADMIN))
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests(SUGGEST_KITS)
                                .then(Commands.argument("seconds", LongArgumentType.longArg(0L))
                                        .executes(ctx -> executeSetCooldown(ctx.getSource(),
                                                StringArgumentType.getString(ctx, "id"),
                                                LongArgumentType.getLong(ctx, "seconds"))))))
                .then(Commands.literal("setcost")
                        .requires(EssentialsPermissions.require(EssentialsPermissions.KIT_ADMIN))
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests(SUGGEST_KITS)
                                .then(Commands.argument("amount", StringArgumentType.word())
                                        .executes(ctx -> executeSetCost(ctx.getSource(),
                                                StringArgumentType.getString(ctx, "id"),
                                                StringArgumentType.getString(ctx, "amount"),
                                                null))
                                        .then(Commands.argument("currency", StringArgumentType.word())
                                                .suggests(SUGGEST_CURRENCIES)
                                                .executes(ctx -> executeSetCost(ctx.getSource(),
                                                        StringArgumentType.getString(ctx, "id"),
                                                        StringArgumentType.getString(ctx, "amount"),
                                                        StringArgumentType.getString(ctx, "currency")))))))
                .then(Commands.literal("setonetime")
                        .requires(EssentialsPermissions.require(EssentialsPermissions.KIT_ADMIN))
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests(SUGGEST_KITS)
                                .then(Commands.argument("value", BoolArgumentType.bool())
                                        .executes(ctx -> executeSetOneTime(ctx.getSource(),
                                                StringArgumentType.getString(ctx, "id"),
                                                BoolArgumentType.getBool(ctx, "value"))))))
                .then(Commands.literal("setfirstjoin")
                        .requires(EssentialsPermissions.require(EssentialsPermissions.KIT_ADMIN))
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests(SUGGEST_KITS)
                                .then(Commands.argument("value", BoolArgumentType.bool())
                                        .executes(ctx -> executeSetFirstJoin(ctx.getSource(),
                                                StringArgumentType.getString(ctx, "id"),
                                                BoolArgumentType.getBool(ctx, "value"))))))
                .then(Commands.literal("seticon")
                        .requires(EssentialsPermissions.require(EssentialsPermissions.KIT_ADMIN))
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests(SUGGEST_KITS)
                                .executes(ctx -> executeSetIcon(ctx.getSource(), StringArgumentType.getString(ctx, "id")))))
                .then(Commands.literal("addcmd")
                        .requires(EssentialsPermissions.require(EssentialsPermissions.KIT_ADMIN))
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests(SUGGEST_KITS)
                                .then(Commands.argument("command", StringArgumentType.greedyString())
                                        .executes(ctx -> executeAddCommand(ctx.getSource(),
                                                StringArgumentType.getString(ctx, "id"),
                                                StringArgumentType.getString(ctx, "command"))))))
                .then(Commands.literal("clearcmds")
                        .requires(EssentialsPermissions.require(EssentialsPermissions.KIT_ADMIN))
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests(SUGGEST_KITS)
                                .executes(ctx -> executeClearCommands(ctx.getSource(), StringArgumentType.getString(ctx, "id")))))
                .then(Commands.literal("edit")
                        .requires(EssentialsPermissions.require(EssentialsPermissions.KIT_ADMIN))
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests(SUGGEST_KITS)
                                .executes(ctx -> executeEditKit(ctx.getSource(), StringArgumentType.getString(ctx, "id")))))
                .then(Commands.literal("delete")
                        .requires(EssentialsPermissions.require(EssentialsPermissions.KIT_ADMIN))
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests(SUGGEST_KITS)
                                .executes(ctx -> executeDeleteKit(ctx.getSource(), StringArgumentType.getString(ctx, "id")))))
                .then(Commands.literal("give")
                        .requires(EssentialsPermissions.require(EssentialsPermissions.KIT_ADMIN))
                        .then(Commands.argument("player", StringArgumentType.word())
                                .suggests(CommandHelper.suggestOnlinePlayers())
                                .then(Commands.argument("id", StringArgumentType.word())
                                        .suggests(SUGGEST_KITS)
                                        .executes(ctx -> executeGiveOther(ctx.getSource(),
                                                StringArgumentType.getString(ctx, "id"),
                                                StringArgumentType.getString(ctx, "player"))))))
                .then(Commands.literal("reset")
                        .requires(EssentialsPermissions.require(EssentialsPermissions.KIT_ADMIN))
                        .then(Commands.argument("player", StringArgumentType.word())
                                .suggests(CommandHelper.suggestOnlinePlayers())
                                .then(Commands.argument("id", StringArgumentType.word())
                                        .suggests(SUGGEST_RESET_TARGET)
                                        .executes(ctx -> executeResetClaim(ctx.getSource(),
                                                StringArgumentType.getString(ctx, "player"),
                                                StringArgumentType.getString(ctx, "id"))))))
                .then(Commands.literal("category")
                        .requires(EssentialsPermissions.require(EssentialsPermissions.KIT_ADMIN))
                        .then(Commands.literal("create")
                                .then(Commands.argument("id", StringArgumentType.word())
                                        .then(Commands.argument("displayName", StringArgumentType.greedyString())
                                                .executes(ctx -> executeCategoryCreate(ctx.getSource(),
                                                        StringArgumentType.getString(ctx, "id"),
                                                        StringArgumentType.getString(ctx, "displayName"))))))
                        .then(Commands.literal("delete")
                                .then(Commands.argument("id", StringArgumentType.word())
                                        .suggests(SUGGEST_CATEGORIES)
                                        .executes(ctx -> executeCategoryDelete(ctx.getSource(),
                                                StringArgumentType.getString(ctx, "id"))))))
                .then(Commands.argument("name", StringArgumentType.word())
                        .suggests(SUGGEST_KITS)
                        .executes(ctx -> executeClaimSelf(ctx.getSource(), StringArgumentType.getString(ctx, "name")))
                        .then(Commands.argument("player", StringArgumentType.word())
                                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_KIT_OTHERS))
                                .suggests(CommandHelper.suggestOnlinePlayers())
                                .executes(ctx -> executeGiveOther(ctx.getSource(),
                                        StringArgumentType.getString(ctx, "name"),
                                        StringArgumentType.getString(ctx, "player"))))));

        dispatcher.register(Commands.literal("kits")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_KITS))
                .executes(ctx -> executeCategoryOrList(ctx.getSource(), false))
                .then(Commands.literal("list")
                        .executes(ctx -> executeCategoryOrList(ctx.getSource(), true)))
                .then(Commands.argument("category", StringArgumentType.word())
                        .suggests(SUGGEST_CATEGORIES)
                        .executes(ctx -> executeOpenCategory(ctx.getSource(), StringArgumentType.getString(ctx, "category")))));

        dispatcher.register(Commands.literal("createkit")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_CREATEKIT))
                .then(Commands.argument("name", StringArgumentType.word())
                        .then(Commands.argument("cooldown", StringArgumentType.word())
                                .executes(ctx -> executeLegacyCreateKit(ctx.getSource(),
                                        StringArgumentType.getString(ctx, "name"),
                                        StringArgumentType.getString(ctx, "cooldown"),
                                        false))
                                .then(Commands.argument("oneTime", BoolArgumentType.bool())
                                        .executes(ctx -> executeLegacyCreateKit(ctx.getSource(),
                                                StringArgumentType.getString(ctx, "name"),
                                                StringArgumentType.getString(ctx, "cooldown"),
                                                BoolArgumentType.getBool(ctx, "oneTime")))))));

        dispatcher.register(Commands.literal("delkit")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_DELKIT))
                .then(Commands.argument("name", StringArgumentType.word())
                        .suggests(SUGGEST_KITS)
                        .executes(ctx -> executeDeleteKit(ctx.getSource(), StringArgumentType.getString(ctx, "name")))));
    }

    private static int executeCategoryOrList(CommandSourceStack source, boolean forceText) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        ServerPlayer viewer = source.getPlayer();
        if (!forceText && viewer != null && EssentialsConfig.get().kitGuiPreviewEnabled()) {
            KitCategoryGui.open(viewer);
            return 1;
        }
        List<EssentialsDatabase.KitRow> kits = KitService.listAccessibleKits(viewer);
        if (kits.isEmpty()) {
            CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, locale.kitListEmpty()));
            return 1;
        }
        CommandHelper.sendSuccess(source, LocaleConfig.render(locale.kitListHeader(), Map.of("count", String.valueOf(kits.size()))));
        long now = System.currentTimeMillis();
        boolean bypassOneTime = viewer != null && EssentialsPermissions.hasBypass(viewer, EssentialsPermissions.KIT_BYPASS);
        boolean bypassCooldown = viewer != null && EssentialsPermissions.hasKitCooldownBypass(viewer);
        for (EssentialsDatabase.KitRow kit : kits) {
            String category = KitService.getDefinition(kit.name()).map(KitDefinition::category).orElse("starter");
            String status = "ready";
            if (viewer != null) {
                KitService.ClaimCheck check = KitService.evaluateClaim(
                        kit,
                        KitService.getClaim(viewer.getUUID(), kit.name()).orElse(null),
                        now,
                        bypassOneTime,
                        bypassCooldown
                );
                status = switch (check.status()) {
                    case OK -> "&aready";
                    case ALREADY_CLAIMED -> "&cclaimed";
                    case ON_COOLDOWN -> "&e" + TimeUtil.formatCompact(check.remainingMillis());
                };
            }
            CommandHelper.sendSuccess(source, "&e" + kit.name() + " &8[" + category + "] &7(" + status + "&7)");
        }
        return 1;
    }

    private static int executeOpenCategory(CommandSourceStack source, String categoryId) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        Optional<KitCategory> catOpt = KitService.getCategory(categoryId);
        if (catOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.kitCategoryNotFound(), Map.of("category", categoryId))));
            return 0;
        }
        ServerPlayer player = playerOpt.get();
        KitCategory cat = catOpt.get();
        if (!EssentialsPermissions.hasCategoryAccess(player, cat.permission())) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.kitNoPermission(), Map.of("name", cat.id()))));
            return 0;
        }
        KitListGui.open(player, cat.id());
        return 1;
    }

    private static int executePreview(CommandSourceStack source, String kitName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        Optional<KitDefinition> kitOpt = KitService.getDefinition(kitName);
        if (kitOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.kitNotFound(), Map.of("name", kitName))));
            return 0;
        }
        KitDefinition kit = kitOpt.get();
        ServerPlayer player = playerOpt.get();
        if (!KitService.hasAccess(player, kit)) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.kitNoPermission(), Map.of("name", kit.id()))));
            return 0;
        }
        KitPreviewGui.open(player, kit, kit.category());
        return 1;
    }

    private static int executeClaimSelf(CommandSourceStack source, String kitName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        Optional<KitDefinition> kitOpt = KitService.getDefinition(kitName);
        if (kitOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.kitNotFound(), Map.of("name", kitName))));
            return 0;
        }
        KitDefinition kit = kitOpt.get();
        ServerPlayer player = playerOpt.get();
        boolean bypassOneTime = EssentialsPermissions.hasBypass(player, EssentialsPermissions.KIT_BYPASS);
        boolean bypassCooldown = EssentialsPermissions.hasKitCooldownBypass(player);
        boolean bypassCost = EssentialsPermissions.hasKitCostBypass(player);
        KitService.ClaimResult result = KitService.claimKit(player, kit, false, bypassOneTime, bypassCooldown, bypassCost);
        KitListGui.sendClaimResultMessage(player, kit, result, locale);
        return result.isSuccess() ? 1 : 0;
    }

    private static int executeGiveOther(CommandSourceStack source, String kitName, String targetQuery) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<KitDefinition> kitOpt = KitService.getDefinition(kitName);
        if (kitOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.kitNotFound(), Map.of("name", kitName))));
            return 0;
        }
        PlayerLookupService.LookupResult lookup = PlayerLookupService.resolve(source.getServer(), targetQuery);
        if (lookup.isAmbiguous()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(
                    locale.player_lookup_ambiguous(),
                    Map.of("input", targetQuery, "matches", PlayerLookupService.formatMatches(lookup.ambiguousMatches()))
            )));
            return 0;
        }
        if (lookup.isNeverJoined()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.player_never_joined(), Map.of("player", targetQuery))));
            return 0;
        }
        ServerPlayer target = source.getServer().getPlayerList().getPlayer(lookup.uuid());
        if (target == null) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.unknownPlayer(), Map.of("player", lookup.name()))));
            return 0;
        }
        KitDefinition kit = kitOpt.get();
        KitService.giveKitBypassingChecks(target, kit);
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.kitGivenOther(), Map.of(
                "name", kit.id(),
                "player", target.getGameProfile().getName()
        ))));
        CommandHelper.sendSuccess(target.createCommandSourceStack(), LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.kitGivenSelf(), Map.of("name", kit.id()))));
        return 1;
    }

    private static int executeResetClaim(CommandSourceStack source, String targetQuery, String kitIdOrAll) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        PlayerLookupService.LookupResult lookup = PlayerLookupService.resolve(source.getServer(), targetQuery);
        if (lookup.isAmbiguous()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(
                    locale.player_lookup_ambiguous(),
                    Map.of("input", targetQuery, "matches", PlayerLookupService.formatMatches(lookup.ambiguousMatches()))
            )));
            return 0;
        }
        if (!lookup.isFound()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.player_never_joined(), Map.of("player", targetQuery))));
            return 0;
        }
        String norm = KitService.normalizeName(kitIdOrAll);
        if (!"all".equals(norm) && KitService.getDefinition(norm).isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.kitNotFound(), Map.of("name", kitIdOrAll))));
            return 0;
        }
        KitService.resetPlayerClaims(lookup.uuid(), norm);
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.kitResetDone(), Map.of(
                "player", lookup.name(),
                "kit", norm
        ))));
        return 1;
    }

    private static int executeAdminCreate(CommandSourceStack source, String id, String category) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        if (!KitService.isValidName(id)) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cKit name must be 1-32 alphanumeric, underscore, or hyphen characters."));
            return 0;
        }
        String normCat = KitCategory.normalizeId(category);
        if (KitService.getCategory(normCat).isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.kitCategoryNotFound(), Map.of("category", normCat))));
            return 0;
        }
        int itemCount = KitService.createOrUpdateKitFromInventory(playerOpt.get(), id, normCat, 0L, false);
        if (itemCount < 0) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cFailed to create kit."));
            return 0;
        }
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.kitCreated(), Map.of(
                "name", KitService.normalizeName(id),
                "items", String.valueOf(itemCount),
                "cooldown", "none",
                "oneTime", "false"
        ))));
        return 1;
    }

    private static int executeLegacyCreateKit(CommandSourceStack source, String name, String rawCooldown, boolean oneTime) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        if (!KitService.isValidName(name)) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cKit name must be 1-32 alphanumeric, underscore, or hyphen characters."));
            return 0;
        }
        long cooldownSeconds;
        if ("0".equals(rawCooldown) || "0s".equalsIgnoreCase(rawCooldown)) {
            cooldownSeconds = 0L;
        } else {
            OptionalLong parsed = TimeUtil.parseDurationSeconds(rawCooldown);
            if (parsed.isEmpty()) {
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                        LocaleConfig.render(locale.invalidDuration(), Map.of("input", rawCooldown))));
                return 0;
            }
            cooldownSeconds = parsed.getAsLong();
        }
        int itemCount = KitService.createKitFromPlayer(playerOpt.get(), name, cooldownSeconds, oneTime);
        if (itemCount < 0) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cFailed to create kit."));
            return 0;
        }
        String cdLabel = cooldownSeconds > 0L ? TimeUtil.formatCompact(cooldownSeconds * 1000L) : "none";
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.kitCreated(), Map.of(
                "name", KitService.normalizeName(name),
                "items", String.valueOf(itemCount),
                "cooldown", cdLabel,
                "oneTime", String.valueOf(oneTime)
        ))));
        return 1;
    }

    private static int executeSetItems(CommandSourceStack source, String kitId) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        if (KitService.getDefinition(kitId).isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.kitNotFound(), Map.of("name", kitId))));
            return 0;
        }
        int count = KitService.setKitItemsFromInventory(playerOpt.get(), kitId);
        if (count < 0) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cFailed saving items for kit '" + kitId + "'."));
            return 0;
        }
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                "&aSaved &f" + count + " &aitem(s) into kits/" + KitService.normalizeName(kitId) + ".toml."));
        return 1;
    }

    private static int executeSetCategory(CommandSourceStack source, String kitId, String categoryId) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<KitDefinition> kitOpt = KitService.getDefinition(kitId);
        if (kitOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.kitNotFound(), Map.of("name", kitId))));
            return 0;
        }
        String normCat = KitCategory.normalizeId(categoryId);
        if (KitService.getCategory(normCat).isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.kitCategoryNotFound(), Map.of("category", normCat))));
            return 0;
        }
        KitService.updateDefinition(kitOpt.get().withCategory(normCat));
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                "&aUpdated category of '&f" + kitOpt.get().id() + "&a' to '&f" + normCat + "&a'."));
        return 1;
    }

    private static int executeSetCooldown(CommandSourceStack source, String kitId, long seconds) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<KitDefinition> kitOpt = KitService.getDefinition(kitId);
        if (kitOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.kitNotFound(), Map.of("name", kitId))));
            return 0;
        }
        KitService.updateDefinition(kitOpt.get().withCooldownSeconds(seconds));
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                "&aUpdated cooldown of '&f" + kitOpt.get().id() + "&a' to &f" + seconds + "s&a."));
        return 1;
    }

    private static int executeSetCost(CommandSourceStack source, String kitId, String rawAmount, String currency) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<KitDefinition> kitOpt = KitService.getDefinition(kitId);
        if (kitOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.kitNotFound(), Map.of("name", kitId))));
            return 0;
        }
        BigDecimal cost;
        try {
            cost = new BigDecimal(rawAmount.trim());
            if (cost.compareTo(BigDecimal.ZERO) < 0) {
                throw new NumberFormatException("negative");
            }
        } catch (NumberFormatException ex) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.payInvalidAmount(), Map.of("input", rawAmount))));
            return 0;
        }
        KitDefinition updated = kitOpt.get().withCost(cost, currency != null ? currency.trim().toLowerCase(Locale.ROOT) : null);
        KitService.updateDefinition(updated);
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                "&aUpdated cost of '&f" + updated.id() + "&a' to &f" + updated.cost().stripTrailingZeros().toPlainString()
                        + " " + updated.currency() + "&a."));
        return 1;
    }

    private static int executeSetOneTime(CommandSourceStack source, String kitId, boolean value) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<KitDefinition> kitOpt = KitService.getDefinition(kitId);
        if (kitOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.kitNotFound(), Map.of("name", kitId))));
            return 0;
        }
        KitService.updateDefinition(kitOpt.get().withOneTime(value));
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                "&aUpdated one_time of '&f" + kitOpt.get().id() + "&a' to &f" + value + "&a."));
        return 1;
    }

    private static int executeSetFirstJoin(CommandSourceStack source, String kitId, boolean value) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<KitDefinition> kitOpt = KitService.getDefinition(kitId);
        if (kitOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.kitNotFound(), Map.of("name", kitId))));
            return 0;
        }
        KitService.updateDefinition(kitOpt.get().withFirstJoin(value));
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                "&aUpdated first_join of '&f" + kitOpt.get().id() + "&a' to &f" + value + "&a."));
        return 1;
    }

    private static int executeSetIcon(CommandSourceStack source, String kitId) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        Optional<KitDefinition> kitOpt = KitService.getDefinition(kitId);
        if (kitOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.kitNotFound(), Map.of("name", kitId))));
            return 0;
        }
        ItemStack held = playerOpt.get().getMainHandItem();
        if (held.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cHold an item in your main hand first."));
            return 0;
        }
        String iconId = KitItemSerializer.describeItemId(held);
        KitService.updateDefinition(kitOpt.get().withIcon(iconId));
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                "&aUpdated icon of '&f" + kitOpt.get().id() + "&a' to &f" + iconId + "&a."));
        return 1;
    }

    private static int executeAddCommand(CommandSourceStack source, String kitId, String rawCmd) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<KitDefinition> kitOpt = KitService.getDefinition(kitId);
        if (kitOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.kitNotFound(), Map.of("name", kitId))));
            return 0;
        }
        String cmd = rawCmd != null ? rawCmd.trim() : "";
        if (cmd.startsWith("/")) {
            cmd = cmd.substring(1).trim();
        }
        if (cmd.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cCommand cannot be empty."));
            return 0;
        }
        KitDefinition existing = kitOpt.get();
        List<String> updatedCmds = new ArrayList<>(existing.commands());
        updatedCmds.add(cmd);
        KitService.updateDefinition(existing.withCommands(updatedCmds, existing.commandDescriptions()));
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                "&aAdded command reward to '&f" + existing.id() + "&a' (total=" + updatedCmds.size() + ")."));
        return 1;
    }

    private static int executeClearCommands(CommandSourceStack source, String kitId) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<KitDefinition> kitOpt = KitService.getDefinition(kitId);
        if (kitOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.kitNotFound(), Map.of("name", kitId))));
            return 0;
        }
        KitService.updateDefinition(kitOpt.get().withCommands(List.of(), List.of()));
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                "&aCleared all command rewards from '&f" + kitOpt.get().id() + "&a'."));
        return 1;
    }

    private static int executeEditKit(CommandSourceStack source, String kitId) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        Optional<KitDefinition> kitOpt = KitService.getDefinition(kitId);
        if (kitOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.kitNotFound(), Map.of("name", kitId))));
            return 0;
        }
        KitEditorGui.open(playerOpt.get(), kitOpt.get());
        return 1;
    }

    private static int executeDeleteKit(CommandSourceStack source, String name) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        if (!KitService.deleteKit(name)) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.kitNotFound(), Map.of("name", name))));
            return 0;
        }
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.kitDeleted(), Map.of("name", KitService.normalizeName(name)))));
        return 1;
    }

    private static int executeCategoryCreate(CommandSourceStack source, String id, String displayName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        if (!KitService.createCategory(id, displayName)) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cFailed to create kit category '" + id + "'."));
            return 0;
        }
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                "&aCreated kit category '&f" + KitCategory.normalizeId(id) + "&a' in config/kits.toml."));
        return 1;
    }

    private static int executeCategoryDelete(CommandSourceStack source, String id) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        if (!KitService.deleteCategory(id)) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.kitCategoryNotFound(), Map.of("category", id))));
            return 0;
        }
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                "&aDeleted kit category '&f" + KitCategory.normalizeId(id) + "&a' from config/kits.toml."));
        return 1;
    }
}
