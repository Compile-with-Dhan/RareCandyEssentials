package com.rarecandy.essentials.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.service.VanishService;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import com.rarecandy.rarecandyapi.player.PlayerUtil;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.Optional;

public final class VanishCommands {

    private VanishCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(buildTree("vanish"));
        dispatcher.register(buildTree("v"));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildTree(String literal) {
        return Commands.literal(literal)
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_VANISH))
                .executes(ctx -> executeSelf(ctx.getSource(), null))
                .then(Commands.literal("on")
                        .executes(ctx -> executeSelf(ctx.getSource(), true)))
                .then(Commands.literal("off")
                        .executes(ctx -> executeSelf(ctx.getSource(), false)))
                .then(Commands.argument("player", StringArgumentType.word())
                        .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_VANISH_OTHERS))
                        .suggests(CommandHelper.suggestOnlinePlayers())
                        .executes(ctx -> executeOther(ctx.getSource(), StringArgumentType.getString(ctx, "player"), null))
                        .then(Commands.literal("on")
                                .executes(ctx -> executeOther(ctx.getSource(), StringArgumentType.getString(ctx, "player"), true)))
                        .then(Commands.literal("off")
                                .executes(ctx -> executeOther(ctx.getSource(), StringArgumentType.getString(ctx, "player"), false))));
    }

    private static int executeSelf(CommandSourceStack source, Boolean forcedState) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer player = playerOpt.get();
        boolean next = forcedState != null ? forcedState : !VanishService.isVanished(player.getUUID());
        VanishService.setVanished(player, next, true);
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, next ? locale.vanishEnabled() : locale.vanishDisabled()));
        return 1;
    }

    private static int executeOther(CommandSourceStack source, String targetName, Boolean forcedState) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> targetOpt = PlayerUtil.resolveOnline(source.getServer(), targetName);
        if (targetOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.unknownPlayer(), Map.of("player", targetName))));
            return 0;
        }
        ServerPlayer target = targetOpt.get();
        boolean next = forcedState != null ? forcedState : !VanishService.isVanished(target.getUUID());
        VanishService.setVanished(target, next, true);
        String msg = LocaleConfig.render(next ? locale.vanishEnabledOther() : locale.vanishDisabledOther(),
                Map.of("player", target.getGameProfile().getName()));
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, msg));
        CommandHelper.sendSuccess(target.createCommandSourceStack(),
                LocaleConfig.withPrefix(locale, next ? locale.vanishEnabled() : locale.vanishDisabled()));
        return 1;
    }
}
