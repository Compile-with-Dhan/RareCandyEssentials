package com.rarecandy.essentials.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.service.DiagnosticsAndWorldService;
import com.rarecandy.essentials.service.RtpService;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import com.rarecandy.rarecandyapi.player.PlayerUtil;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.loading.FMLPaths;

import java.util.Map;
import java.util.Optional;

public final class RtpCommands {

    private RtpCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(buildRtpTree("rtp"));
        dispatcher.register(buildRtpTree("tpr"));

        dispatcher.register(Commands.literal("settpr")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_SET_TPR))
                .executes(ctx -> executeSetTpr(ctx.getSource(), null, null))
                .then(Commands.argument("minRadius", IntegerArgumentType.integer(0, 100_000))
                        .then(Commands.argument("maxRadius", IntegerArgumentType.integer(16, 500_000))
                                .executes(ctx -> executeSetTpr(
                                        ctx.getSource(),
                                        IntegerArgumentType.getInteger(ctx, "minRadius"),
                                        IntegerArgumentType.getInteger(ctx, "maxRadius")
                                )))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildRtpTree(String literal) {
        return Commands.literal(literal)
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_RTP))
                .executes(ctx -> executeRtp(ctx.getSource(), null, null))
                .then(Commands.argument("world", StringArgumentType.word())
                        .executes(ctx -> executeRtp(ctx.getSource(), StringArgumentType.getString(ctx, "world"), null))
                        .then(Commands.argument("player", StringArgumentType.word())
                                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_TP))
                                .suggests(CommandHelper.suggestOnlinePlayers())
                                .executes(ctx -> executeRtp(
                                        ctx.getSource(),
                                        StringArgumentType.getString(ctx, "world"),
                                        StringArgumentType.getString(ctx, "player")
                                ))));
    }

    private static int executeRtp(CommandSourceStack source, String worldArg, String playerArg) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        ServerPlayer target;
        boolean instant = false;
        if (playerArg != null && !playerArg.isBlank()) {
            Optional<ServerPlayer> targetOpt = PlayerUtil.resolveOnline(source.getServer(), playerArg);
            if (targetOpt.isEmpty()) {
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                        LocaleConfig.render(locale.unknownPlayer(), Map.of("player", playerArg))));
                return 0;
            }
            target = targetOpt.get();
            instant = true;
        } else {
            Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(
                    source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
            if (playerOpt.isEmpty()) {
                return 0;
            }
            target = playerOpt.get();
        }
        ServerLevel level = target.serverLevel();
        if (worldArg != null && !worldArg.isBlank()) {
            Optional<ServerLevel> resolved = DiagnosticsAndWorldService.resolveWorld(source.getServer(), worldArg);
            if (resolved.isEmpty()) {
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                        LocaleConfig.render(locale.spawnWorldMissing(), Map.of("world", worldArg))));
                return 0;
            }
            level = resolved.get();
        }
        return RtpService.initiateRtp(target, level, instant) ? 1 : 0;
    }

    private static int executeSetTpr(CommandSourceStack source, Integer minRadiusArg, Integer maxRadiusArg) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(
                source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer player = playerOpt.get();
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        String worldId = player.serverLevel().dimension().location().toString();
        int minR = minRadiusArg != null ? minRadiusArg : config.rtpMinRadius();
        int maxR = maxRadiusArg != null ? Math.max(minR + 16, maxRadiusArg) : config.rtpMaxRadius();
        EssentialsConfig.RtpCenter center = new EssentialsConfig.RtpCenter(player.getX(), player.getZ(), minR, maxR);
        EssentialsConfig.ConfigSnapshot updated = config.withRtpCenter(worldId, center);
        if (!EssentialsConfig.saveRtpCenters(FMLPaths.CONFIGDIR.get(), updated)) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cFailed to save config/gameplay.toml."));
            return 0;
        }
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.rtpCenterSet(), Map.of(
                        "world", worldId,
                        "x", String.valueOf((int) Math.floor(player.getX())),
                        "z", String.valueOf((int) Math.floor(player.getZ())),
                        "min", String.valueOf(minR),
                        "max", String.valueOf(maxR)
                ))));
        return 1;
    }
}
