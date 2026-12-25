package com.rarecandy.essentials.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.rarecandy.essentials.chat.TablistService;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.service.AfkService;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;

public final class AfkCommands {

    private AfkCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("afk")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_AFK))
                .executes(ctx -> executeToggleAfk(ctx.getSource(), null))
                .then(Commands.argument("reason", StringArgumentType.greedyString())
                        .executes(ctx -> executeToggleAfk(ctx.getSource(), StringArgumentType.getString(ctx, "reason")))));
    }

    private static int executeToggleAfk(CommandSourceStack source, String reason) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer player = playerOpt.get();
        boolean currentlyAfk = AfkService.isAfk(player.getUUID());
        boolean nextAfk = !currentlyAfk || (reason != null && !reason.isBlank());
        AfkService.setAfk(player.getUUID(), nextAfk, nextAfk ? reason : null, System.currentTimeMillis());
        if (nextAfk) {
            AfkService.broadcastAfkEnter(player, reason);
        } else {
            AfkService.broadcastAfkExit(player);
        }
        TablistService.refreshPlayer(player);
        return 1;
    }
}
