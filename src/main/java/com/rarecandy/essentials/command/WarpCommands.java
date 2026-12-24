package com.rarecandy.essentials.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.service.TeleportService;
import com.rarecandy.essentials.service.WarpService;
import com.rarecandy.essentials.storage.StoredLocation;
import com.rarecandy.essentials.ui.WarpBrowserGui;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import com.rarecandy.rarecandyapi.player.PlayerUtil;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class WarpCommands {

    private WarpCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("setwarp")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_SETWARP))
                .then(Commands.argument("name", StringArgumentType.word())
                        .executes(ctx -> executeSetWarp(ctx.getSource(), StringArgumentType.getString(ctx, "name")))));

        dispatcher.register(Commands.literal("delwarp")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_DELWARP))
                .then(Commands.argument("name", StringArgumentType.word())
                        .suggests(CommandHelper.suggest(() -> WarpService.snapshotAll().keySet()))
                        .executes(ctx -> executeDelWarp(ctx.getSource(), StringArgumentType.getString(ctx, "name")))));

        dispatcher.register(Commands.literal("warps")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_WARPS))
                .executes(ctx -> executeWarpsDefault(ctx.getSource()))
                .then(Commands.literal("gui")
                        .executes(ctx -> executeWarpsGui(ctx.getSource())))
                .then(Commands.literal("list")
                        .executes(ctx -> executeListWarps(ctx.getSource()))));

        dispatcher.register(Commands.literal("warp")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_WARP))
                .executes(ctx -> executeListWarps(ctx.getSource()))
                .then(Commands.argument("name", StringArgumentType.word())
                        .suggests((ctx, builder) -> {
                            ServerPlayer sp = ctx.getSource().getEntity() instanceof ServerPlayer p ? p : null;
                            return CommandHelper.suggest(WarpService.listAccessibleWarpNames(sp)).getSuggestions(ctx, builder);
                        })
                        .executes(ctx -> executeWarpSelf(ctx.getSource(), StringArgumentType.getString(ctx, "name")))
                        .then(Commands.argument("player", StringArgumentType.word())
                                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_WARP_OTHERS))
                                .suggests(CommandHelper.suggestOnlinePlayers())
                                .executes(ctx -> executeWarpOther(
                                        ctx.getSource(),
                                        StringArgumentType.getString(ctx, "name"),
                                        StringArgumentType.getString(ctx, "player")
                                )))));
    }

    private static int executeSetWarp(CommandSourceStack source, String rawName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        if (!WarpService.isValidName(rawName)) {
            String msg = LocaleConfig.render(locale.warpInvalidName(), Map.of("name", rawName));
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, msg));
            return 0;
        }
        ServerPlayer player = playerOpt.get();
        String name = WarpService.normalizeName(rawName);
        StoredLocation location = TeleportService.captureLocation(player);
        WarpService.setWarp(name, location, player.getGameProfile().getName());
        String msg = LocaleConfig.render(locale.warpSet(), Map.of(
                "name", name,
                "world", location.worldId(),
                "x", location.formatX(),
                "y", location.formatY(),
                "z", location.formatZ()
        ));
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, msg));
        return 1;
    }

    private static int executeDelWarp(CommandSourceStack source, String rawName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        String name = WarpService.normalizeName(rawName);
        if (!WarpService.deleteWarp(name)) {
            String msg = LocaleConfig.render(locale.warpNotFound(), Map.of("name", name));
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, msg));
            return 0;
        }
        String msg = LocaleConfig.render(locale.warpDeleted(), Map.of("name", name));
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, msg));
        return 1;
    }

    private static int executeWarpsDefault(CommandSourceStack source) {
        if (EssentialsConfig.get().warpsGuiDefault() && source.getEntity() instanceof ServerPlayer sp) {
            WarpBrowserGui.open(sp);
            return 1;
        }
        return executeListWarps(source);
    }

    private static int executeWarpsGui(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        WarpBrowserGui.open(playerOpt.get());
        return 1;
    }

    private static int executeListWarps(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        ServerPlayer player = source.getEntity() instanceof ServerPlayer sp ? sp : null;
        List<String> names = WarpService.listAccessibleWarpNames(player);
        String header = LocaleConfig.render(locale.warpListHeader(), Map.of("count", String.valueOf(names.size())));
        CommandHelper.sendSuccess(source, header);
        if (names.isEmpty()) {
            CommandHelper.sendSuccess(source, locale.warpListEmpty());
            return 1;
        }
        for (String name : names) {
            CommandHelper.sendSuccess(source, LocaleConfig.render(locale.warpListEntry(), Map.of("name", name)));
        }
        return 1;
    }

    private static int executeWarpSelf(CommandSourceStack source, String rawName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer player = playerOpt.get();
        String name = WarpService.normalizeName(rawName);
        Optional<StoredLocation> warpOpt = WarpService.getWarp(name);
        if (warpOpt.isEmpty()) {
            String msg = LocaleConfig.render(locale.warpNotFound(), Map.of("name", name));
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, msg));
            return 0;
        }
        if (!EssentialsPermissions.hasWarpAccess(player, name, EssentialsConfig.get().perWarpPermission())) {
            String msg = LocaleConfig.render(locale.warpNoPermission(), Map.of("name", name));
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, msg));
            return 0;
        }
        boolean ok = TeleportService.requestTeleport(player, warpOpt.get(), false, true, () -> {
            String msg = LocaleConfig.render(LocaleConfig.get().warpTeleportSelf(), Map.of("name", name));
            CommandHelper.sendSuccess(player.createCommandSourceStack(), LocaleConfig.withPrefix(LocaleConfig.get(), msg));
        });
        return ok ? 1 : 0;
    }

    private static int executeWarpOther(CommandSourceStack source, String rawName, String targetName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        String name = WarpService.normalizeName(rawName);
        Optional<StoredLocation> warpOpt = WarpService.getWarp(name);
        if (warpOpt.isEmpty()) {
            String msg = LocaleConfig.render(locale.warpNotFound(), Map.of("name", name));
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, msg));
            return 0;
        }
        Optional<ServerPlayer> targetOpt = PlayerUtil.resolveOnline(source.getServer(), targetName);
        if (targetOpt.isEmpty()) {
            String msg = LocaleConfig.render(locale.unknownPlayer(), Map.of("player", targetName));
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, msg));
            return 0;
        }
        ServerPlayer target = targetOpt.get();
        boolean isOther = !(source.getEntity() instanceof ServerPlayer sp) || !sp.getUUID().equals(target.getUUID());
        boolean ok = TeleportService.executeTeleportNow(target, warpOpt.get(), true, true, () -> {
            LocaleConfig.LocaleSnapshot l = LocaleConfig.get();
            if (isOther) {
                String senderMsg = LocaleConfig.render(l.warpTeleportOtherSender(), Map.of(
                        "player", target.getGameProfile().getName(),
                        "name", name
                ));
                String targetMsg = LocaleConfig.render(l.warpTeleportOtherTarget(), Map.of("name", name));
                CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(l, senderMsg));
                CommandHelper.sendSuccess(target.createCommandSourceStack(), LocaleConfig.withPrefix(l, targetMsg));
            } else {
                String msg = LocaleConfig.render(l.warpTeleportSelf(), Map.of("name", name));
                CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(l, msg));
            }
        });
        return ok ? 1 : 0;
    }
}
