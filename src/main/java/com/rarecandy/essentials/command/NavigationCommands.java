package com.rarecandy.essentials.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.service.NavigationService;
import com.rarecandy.essentials.service.TeleportService;
import com.rarecandy.essentials.storage.StoredLocation;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

public final class NavigationCommands {

    private NavigationCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("top")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_TOP))
                .executes(ctx -> executeNav(ctx.getSource(), NavigationService::findTop, false)));

        dispatcher.register(Commands.literal("jump")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_JUMP))
                .executes(ctx -> executeNav(ctx.getSource(), NavigationService::findJump, false)));

        dispatcher.register(Commands.literal("j")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_JUMP))
                .executes(ctx -> executeNav(ctx.getSource(), NavigationService::findJump, false)));

        dispatcher.register(Commands.literal("thru")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_THRU))
                .executes(ctx -> executeNav(ctx.getSource(), NavigationService::findThru, true)));

        dispatcher.register(Commands.literal("ascend")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_ASCEND))
                .executes(ctx -> executeNav(ctx.getSource(), p -> NavigationService.findAscend(p, 1), false))
                .then(Commands.argument("levels", IntegerArgumentType.integer(1, 16))
                        .executes(ctx -> executeNav(ctx.getSource(),
                                p -> NavigationService.findAscend(p, IntegerArgumentType.getInteger(ctx, "levels")), false))));

        dispatcher.register(Commands.literal("asc")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_ASCEND))
                .executes(ctx -> executeNav(ctx.getSource(), p -> NavigationService.findAscend(p, 1), false))
                .then(Commands.argument("levels", IntegerArgumentType.integer(1, 16))
                        .executes(ctx -> executeNav(ctx.getSource(),
                                p -> NavigationService.findAscend(p, IntegerArgumentType.getInteger(ctx, "levels")), false))));

        dispatcher.register(Commands.literal("descend")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_DESCEND))
                .executes(ctx -> executeNav(ctx.getSource(), p -> NavigationService.findDescend(p, 1), false))
                .then(Commands.argument("levels", IntegerArgumentType.integer(1, 16))
                        .executes(ctx -> executeNav(ctx.getSource(),
                                p -> NavigationService.findDescend(p, IntegerArgumentType.getInteger(ctx, "levels")), false))));

        dispatcher.register(Commands.literal("desc")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_DESCEND))
                .executes(ctx -> executeNav(ctx.getSource(), p -> NavigationService.findDescend(p, 1), false))
                .then(Commands.argument("levels", IntegerArgumentType.integer(1, 16))
                        .executes(ctx -> executeNav(ctx.getSource(),
                                p -> NavigationService.findDescend(p, IntegerArgumentType.getInteger(ctx, "levels")), false))));
    }

    private static int executeNav(
            CommandSourceStack source,
            Function<ServerPlayer, Optional<StoredLocation>> finder,
            boolean isThru
    ) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer player = playerOpt.get();
        Optional<StoredLocation> targetOpt = finder.apply(player);
        if (targetOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, isThru ? locale.navNoWall() : locale.navNoSpot()));
            return 0;
        }
        StoredLocation dest = targetOpt.get();
        boolean ok = TeleportService.executeTeleportNow(player, dest, true, false, () -> {
            String msg = LocaleConfig.render(LocaleConfig.get().navSuccess(), Map.of(
                    "world", dest.worldId(),
                    "x", dest.formatX(),
                    "y", dest.formatY(),
                    "z", dest.formatZ()
            ));
            CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(LocaleConfig.get(), msg));
        });
        return ok ? 1 : 0;
    }
}
