package com.rarecandy.essentials.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.service.InventoryInspectionService;
import com.rarecandy.essentials.ui.StaffPlayerBrowserGui;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import com.rarecandy.rarecandyapi.player.PlayerUtil;
import com.rarecandy.rarecandyapi.text.MessageUtil;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.Optional;

public final class StaffUtilityCommands {

    private StaffUtilityCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("invsee")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_INVSEE))
                .then(Commands.argument("player", StringArgumentType.word())
                        .suggests(CommandHelper.suggestOnlinePlayers())
                        .executes(ctx -> executeInvsee(ctx.getSource(), StringArgumentType.getString(ctx, "player")))));

        dispatcher.register(buildEnderChestTree("enderchest"));
        dispatcher.register(buildEnderChestTree("ec"));

        dispatcher.register(buildClearTree("clearinventory"));
        dispatcher.register(buildClearTree("ci"));
        if (EssentialsConfig.get().overrideVanillaModeration()) {
            dispatcher.register(buildClearTree("clear"));
        }

        dispatcher.register(Commands.literal("clearinventoryconfirmtoggle")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_CI_CONFIRM_TOGGLE))
                .executes(ctx -> executeCiConfirmToggle(ctx.getSource())));
        dispatcher.register(Commands.literal("ciconfirmtoggle")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_CI_CONFIRM_TOGGLE))
                .executes(ctx -> executeCiConfirmToggle(ctx.getSource())));

        dispatcher.register(Commands.literal("staffgui")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_STAFFGUI))
                .executes(ctx -> executeStaffGui(ctx.getSource())));

        dispatcher.register(Commands.literal("sudo")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_SUDO))
                .then(Commands.argument("player", StringArgumentType.word())
                        .suggests(CommandHelper.suggestOnlinePlayers())
                        .then(Commands.argument("command", StringArgumentType.greedyString())
                                .executes(ctx -> executeSudo(
                                        ctx.getSource(),
                                        StringArgumentType.getString(ctx, "player"),
                                        StringArgumentType.getString(ctx, "command")
                                )))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildEnderChestTree(String literal) {
        return Commands.literal(literal)
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_ENDERCHEST))
                .executes(ctx -> executeEnderChestSelf(ctx.getSource()))
                .then(Commands.argument("player", StringArgumentType.word())
                        .requires(EssentialsPermissions.require(EssentialsPermissions.ENDERCHEST_OTHERS))
                        .suggests(CommandHelper.suggestOnlinePlayers())
                        .executes(ctx -> executeEnderChestOther(ctx.getSource(), StringArgumentType.getString(ctx, "player"))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildClearTree(String literal) {
        return Commands.literal(literal)
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_CLEAR))
                .executes(ctx -> executeClearSelf(ctx.getSource()))
                .then(Commands.argument("player", StringArgumentType.word())
                        .requires(EssentialsPermissions.require(EssentialsPermissions.CLEAR_OTHERS))
                        .suggests(CommandHelper.suggestOnlinePlayers())
                        .executes(ctx -> executeClearOther(ctx.getSource(), StringArgumentType.getString(ctx, "player"), null))
                        .then(Commands.argument("item", StringArgumentType.greedyString())
                                .suggests(CommandHelper.suggestItems())
                                .executes(ctx -> executeClearOther(
                                        ctx.getSource(),
                                        StringArgumentType.getString(ctx, "player"),
                                        StringArgumentType.getString(ctx, "item")
                                ))));
    }

    private static int executeInvsee(CommandSourceStack source, String targetName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> viewerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (viewerOpt.isEmpty()) {
            return 0;
        }
        Optional<ServerPlayer> targetOpt = PlayerUtil.resolveOnline(source.getServer(), targetName);
        if (targetOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.unknownPlayer(), Map.of("player", targetName))));
            return 0;
        }
        ServerPlayer viewer = viewerOpt.get();
        boolean allowModify = EssentialsPermissions.has(viewer, EssentialsPermissions.INVSEE_MODIFY);
        InventoryInspectionService.openInvsee(viewer, targetOpt.get(), allowModify);
        return 1;
    }

    private static int executeEnderChestSelf(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> viewerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (viewerOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer player = viewerOpt.get();
        InventoryInspectionService.openEnderChest(player, player, true);
        return 1;
    }

    private static int executeEnderChestOther(CommandSourceStack source, String targetName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> viewerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (viewerOpt.isEmpty()) {
            return 0;
        }
        Optional<ServerPlayer> targetOpt = PlayerUtil.resolveOnline(source.getServer(), targetName);
        if (targetOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.unknownPlayer(), Map.of("player", targetName))));
            return 0;
        }
        ServerPlayer viewer = viewerOpt.get();
        boolean allowModify = EssentialsPermissions.has(viewer, EssentialsPermissions.ENDERCHEST_MODIFY_OTHERS);
        InventoryInspectionService.openEnderChest(viewer, targetOpt.get(), allowModify);
        return 1;
    }

    private static int executeCiConfirmToggle(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        boolean enabled = InventoryInspectionService.toggleCiConfirm(playerOpt.get().getUUID());
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, enabled ? locale.ciConfirmOn() : locale.ciConfirmOff()));
        return 1;
    }

    private static int executeStaffGui(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        if (!EssentialsConfig.get().staffGuiEnabled()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cStaff GUI is currently disabled."));
            return 0;
        }
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        StaffPlayerBrowserGui.open(playerOpt.get());
        return 1;
    }

    private static int executeClearSelf(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer player = playerOpt.get();
        if (!InventoryInspectionService.consumeOrArmCiConfirm(player.getUUID(), System.currentTimeMillis())) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, locale.ciConfirmRequired()));
            return 0;
        }
        int removed = InventoryInspectionService.clearInventory(player, null);
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.clearDone(), Map.of("count", String.valueOf(removed), "player", player.getGameProfile().getName()))));
        return 1;
    }

    private static int executeClearOther(CommandSourceStack source, String targetName, String itemId) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> targetOpt = PlayerUtil.resolveOnline(source.getServer(), targetName);
        if (targetOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.unknownPlayer(), Map.of("player", targetName))));
            return 0;
        }
        ServerPlayer target = targetOpt.get();
        ServerPlayer actor = source.getEntity() instanceof ServerPlayer sp ? sp : null;
        if (actor != null && !actor.getUUID().equals(target.getUUID())
                && EssentialsPermissions.hasBypass(target, EssentialsPermissions.CLEAR_EXEMPT)) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.punishmentExempt(), Map.of("target", target.getGameProfile().getName()))));
            return 0;
        }
        int removed = InventoryInspectionService.clearInventory(target, itemId);
        if (removed < 0) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cUnknown item id '" + itemId + "'."));
            return 0;
        }
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.clearDone(), Map.of("count", String.valueOf(removed), "player", target.getGameProfile().getName()))));
        return 1;
    }

    private static int executeSudo(CommandSourceStack source, String targetName, String rawAction) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> targetOpt = PlayerUtil.resolveOnline(source.getServer(), targetName);
        if (targetOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.unknownPlayer(), Map.of("player", targetName))));
            return 0;
        }
        ServerPlayer target = targetOpt.get();
        ServerPlayer actor = source.getEntity() instanceof ServerPlayer sp ? sp : null;
        if (actor != null && EssentialsPermissions.hasBypass(target, EssentialsPermissions.SUDO_EXEMPT)) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.sudoExempt(), Map.of("player", target.getGameProfile().getName()))));
            return 0;
        }
        String trimmed = rawAction.trim();
        if (InventoryInspectionService.isSudoChat(trimmed)) {
            String message = InventoryInspectionService.stripSudoChatPrefix(trimmed);
            MessageUtil.broadcast("<" + target.getGameProfile().getName() + "> " + message);
        } else {
            String command = trimmed.startsWith("/") ? trimmed.substring(1) : trimmed;
            source.getServer().getCommands().performPrefixedCommand(target.createCommandSourceStack(), command);
        }
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.sudoDone(), Map.of("player", target.getGameProfile().getName()))));
        return 1;
    }
}
