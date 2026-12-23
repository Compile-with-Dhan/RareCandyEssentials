package com.rarecandy.essentials.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.service.KitService;
import com.rarecandy.essentials.storage.EssentialsDatabase;
import com.rarecandy.essentials.ui.KitListGui;
import com.rarecandy.essentials.ui.KitPreviewGui;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import com.rarecandy.rarecandyapi.player.PlayerUtil;
import com.rarecandy.rarecandyapi.util.TimeUtil;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;

public final class KitCommands {

    private KitCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("kit")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_KIT))
                .executes(ctx -> executeListOrGui(ctx.getSource(), false))
                .then(Commands.literal("preview")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    for (String key : KitService.snapshotKits().keySet()) {
                                        builder.suggest(key);
                                    }
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> executePreview(ctx.getSource(), StringArgumentType.getString(ctx, "name")))))
                .then(Commands.argument("name", StringArgumentType.word())
                        .suggests((ctx, builder) -> {
                            for (String key : KitService.snapshotKits().keySet()) {
                                builder.suggest(key);
                            }
                            return builder.buildFuture();
                        })
                        .executes(ctx -> executeClaimSelf(ctx.getSource(), StringArgumentType.getString(ctx, "name")))
                        .then(Commands.argument("player", StringArgumentType.word())
                                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_KIT_OTHERS))
                                .suggests(CommandHelper.suggestOnlinePlayers())
                                .executes(ctx -> executeGiveOther(ctx.getSource(),
                                        StringArgumentType.getString(ctx, "name"),
                                        StringArgumentType.getString(ctx, "player"))))));

        dispatcher.register(Commands.literal("kits")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_KITS))
                .executes(ctx -> executeListOrGui(ctx.getSource(), false))
                .then(Commands.literal("list")
                        .executes(ctx -> executeListOrGui(ctx.getSource(), true))));

        dispatcher.register(Commands.literal("createkit")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_CREATEKIT))
                .then(Commands.argument("name", StringArgumentType.word())
                        .then(Commands.argument("cooldown", StringArgumentType.word())
                                .executes(ctx -> executeCreateKit(ctx.getSource(),
                                        StringArgumentType.getString(ctx, "name"),
                                        StringArgumentType.getString(ctx, "cooldown"),
                                        false))
                                .then(Commands.argument("oneTime", BoolArgumentType.bool())
                                        .executes(ctx -> executeCreateKit(ctx.getSource(),
                                                StringArgumentType.getString(ctx, "name"),
                                                StringArgumentType.getString(ctx, "cooldown"),
                                                BoolArgumentType.getBool(ctx, "oneTime")))))));

        dispatcher.register(Commands.literal("delkit")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_DELKIT))
                .then(Commands.argument("name", StringArgumentType.word())
                        .suggests((ctx, builder) -> {
                            for (String key : KitService.snapshotKits().keySet()) {
                                builder.suggest(key);
                            }
                            return builder.buildFuture();
                        })
                        .executes(ctx -> executeDeleteKit(ctx.getSource(), StringArgumentType.getString(ctx, "name")))));
    }

    private static int executeListOrGui(CommandSourceStack source, boolean forceText) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        ServerPlayer viewer = source.getPlayer();
        if (!forceText && viewer != null && EssentialsConfig.get().kitGuiPreviewEnabled()) {
            KitListGui.open(viewer);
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
        boolean bypassCooldown = viewer != null && EssentialsPermissions.hasBypass(viewer, EssentialsPermissions.KIT_COOLDOWN_BYPASS);
        for (EssentialsDatabase.KitRow kit : kits) {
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
            CommandHelper.sendSuccess(source, "&e" + kit.name() + " &7(" + status + "&7)");
        }
        return 1;
    }

    private static int executePreview(CommandSourceStack source, String kitName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        Optional<EssentialsDatabase.KitRow> kitOpt = KitService.getKit(kitName);
        if (kitOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.kitNotFound(), Map.of("name", kitName))));
            return 0;
        }
        EssentialsDatabase.KitRow kit = kitOpt.get();
        ServerPlayer player = playerOpt.get();
        if (!EssentialsPermissions.hasKitAccess(player, kit.name())) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.kitNoPermission(), Map.of("name", kit.name()))));
            return 0;
        }
        KitPreviewGui.open(player, kit);
        return 1;
    }

    private static int executeClaimSelf(CommandSourceStack source, String kitName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        Optional<EssentialsDatabase.KitRow> kitOpt = KitService.getKit(kitName);
        if (kitOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.kitNotFound(), Map.of("name", kitName))));
            return 0;
        }
        EssentialsDatabase.KitRow kit = kitOpt.get();
        ServerPlayer player = playerOpt.get();
        if (!EssentialsPermissions.hasKitAccess(player, kit.name())) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.kitNoPermission(), Map.of("name", kit.name()))));
            return 0;
        }
        boolean bypassOneTime = EssentialsPermissions.hasBypass(player, EssentialsPermissions.KIT_BYPASS);
        boolean bypassCooldown = EssentialsPermissions.hasBypass(player, EssentialsPermissions.KIT_COOLDOWN_BYPASS);
        KitService.ClaimCheck check = KitService.evaluateClaim(
                kit,
                KitService.getClaim(player.getUUID(), kit.name()).orElse(null),
                System.currentTimeMillis(),
                bypassOneTime,
                bypassCooldown
        );
        switch (check.status()) {
            case ALREADY_CLAIMED -> {
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                        LocaleConfig.render(locale.kitAlreadyClaimed(), Map.of("name", kit.name()))));
                return 0;
            }
            case ON_COOLDOWN -> {
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.kitCooldown(), Map.of(
                        "name", kit.name(),
                        "remaining", TimeUtil.formatDuration(check.remainingMillis())
                ))));
                return 0;
            }
            case OK -> {
                KitService.deliverKit(player, kit, true);
                CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                        LocaleConfig.render(locale.kitGivenSelf(), Map.of("name", kit.name()))));
                return 1;
            }
            default -> {
                return 0;
            }
        }
    }

    private static int executeGiveOther(CommandSourceStack source, String kitName, String targetName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<EssentialsDatabase.KitRow> kitOpt = KitService.getKit(kitName);
        if (kitOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.kitNotFound(), Map.of("name", kitName))));
            return 0;
        }
        Optional<ServerPlayer> targetOpt = PlayerUtil.resolveOnline(source.getServer(), targetName);
        if (targetOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.unknownPlayer(), Map.of("player", targetName))));
            return 0;
        }
        EssentialsDatabase.KitRow kit = kitOpt.get();
        ServerPlayer target = targetOpt.get();
        KitService.deliverKit(target, kit, false);
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.kitGivenOther(), Map.of(
                "name", kit.name(),
                "player", target.getGameProfile().getName()
        ))));
        CommandHelper.sendSuccess(target.createCommandSourceStack(), LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.kitGivenSelf(), Map.of("name", kit.name()))));
        return 1;
    }

    private static int executeCreateKit(CommandSourceStack source, String name, String rawCooldown, boolean oneTime) {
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
}
