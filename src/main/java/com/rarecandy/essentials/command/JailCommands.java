package com.rarecandy.essentials.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.service.HomeService;
import com.rarecandy.essentials.service.JailService;
import com.rarecandy.essentials.service.PunishmentService;
import com.rarecandy.essentials.service.TeleportService;
import com.rarecandy.essentials.storage.StoredLocation;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import com.rarecandy.rarecandyapi.player.PlayerUtil;
import com.rarecandy.rarecandyapi.util.TimeUtil;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;

public final class JailCommands {

    private JailCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("setjail")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_SETJAIL))
                .then(Commands.argument("name", StringArgumentType.word())
                        .executes(ctx -> executeSetJail(ctx.getSource(), StringArgumentType.getString(ctx, "name")))));

        dispatcher.register(Commands.literal("deljail")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_DELJAIL))
                .then(Commands.argument("name", StringArgumentType.word())
                        .suggests(CommandHelper.suggest(() -> JailService.snapshotJails().keySet()))
                        .executes(ctx -> executeDelJail(ctx.getSource(), StringArgumentType.getString(ctx, "name")))));

        dispatcher.register(Commands.literal("jails")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_JAILS))
                .executes(ctx -> executeListJails(ctx.getSource())));

        dispatcher.register(Commands.literal("jail")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_JAIL))
                .then(Commands.argument("player", StringArgumentType.word())
                        .suggests(CommandHelper.suggestOnlinePlayers())
                        .then(Commands.argument("jail", StringArgumentType.word())
                                .suggests(CommandHelper.suggest(() -> JailService.snapshotJails().keySet()))
                                .executes(ctx -> executeJail(
                                        ctx.getSource(),
                                        StringArgumentType.getString(ctx, "player"),
                                        StringArgumentType.getString(ctx, "jail"),
                                        null
                                ))
                                .then(Commands.argument("durationOrReason", StringArgumentType.greedyString())
                                        .executes(ctx -> executeJail(
                                                ctx.getSource(),
                                                StringArgumentType.getString(ctx, "player"),
                                                StringArgumentType.getString(ctx, "jail"),
                                                StringArgumentType.getString(ctx, "durationOrReason")
                                        ))))));

        dispatcher.register(Commands.literal("unjail")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_UNJAIL))
                .then(Commands.argument("player", StringArgumentType.word())
                        .suggests(CommandHelper.suggestOnlinePlayers())
                        .executes(ctx -> executeUnjail(ctx.getSource(), StringArgumentType.getString(ctx, "player")))));
    }

    private static int executeSetJail(CommandSourceStack source, String rawName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer player = playerOpt.get();
        if (!JailService.isValidName(rawName)) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cInvalid jail name. Use 1-32 letters, numbers, '_' or '-'."));
            return 0;
        }
        String name = JailService.normalizeName(rawName);
        StoredLocation loc = TeleportService.captureLocation(player);
        JailService.setJail(name, loc, player.getGameProfile().getName());
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.jailSet(), Map.of(
                "name", name,
                "world", loc.worldId(),
                "x", loc.formatX(),
                "y", loc.formatY(),
                "z", loc.formatZ()
        ))));
        return 1;
    }

    private static int executeDelJail(CommandSourceStack source, String rawName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        String name = JailService.normalizeName(rawName);
        if (!JailService.deleteJail(name)) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.jailNotFound(), Map.of("name", name))));
            return 0;
        }
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.jailDeleted(), Map.of("name", name))));
        return 1;
    }

    private static int executeListJails(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        List<String> names = new ArrayList<>(JailService.snapshotJails().keySet());
        Collections.sort(names);
        CommandHelper.sendSuccess(source, LocaleConfig.render(locale.jailListHeader(), Map.of("count", String.valueOf(names.size()))));
        if (names.isEmpty()) {
            CommandHelper.sendSuccess(source, locale.jailListEmpty());
            return 1;
        }
        CommandHelper.sendSuccess(source, "&e" + String.join(", ", names));
        return 1;
    }

    private static int executeJail(CommandSourceStack source, String targetName, String jailName, String tail) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        String normalizedJail = JailService.normalizeName(jailName);
        if (JailService.getJail(normalizedJail).isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.jailNotFound(), Map.of("name", normalizedJail))));
            return 0;
        }
        ServerPlayer actor = source.getEntity() instanceof ServerPlayer sp ? sp : null;
        UUID actorUuid = actor != null ? actor.getUUID() : null;
        String actorName = actor != null ? actor.getGameProfile().getName() : "Console";

        Optional<UUID> targetUuidOpt = HomeService.resolvePlayerUuid(source.getServer(), targetName);
        if (targetUuidOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.unknownPlayer(), Map.of("player", targetName))));
            return 0;
        }
        UUID targetUuid = targetUuidOpt.get();
        Optional<ServerPlayer> onlineOpt = PlayerUtil.resolveOnline(source.getServer(), targetUuid);
        if (onlineOpt.isPresent() && actor != null && EssentialsPermissions.hasBypass(onlineOpt.get(), EssentialsPermissions.JAIL_EXEMPT)) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.punishmentExempt(), Map.of("target", targetName))));
            return 0;
        }

        long now = System.currentTimeMillis();
        long expiresAt = 0L;
        String reason = null;
        if (tail != null && !tail.isBlank()) {
            String trimmed = tail.trim();
            int space = trimmed.indexOf(' ');
            String first = space > 0 ? trimmed.substring(0, space) : trimmed;
            OptionalLong dur = TimeUtil.parseDurationMillis(first);
            if (dur.isPresent() && dur.getAsLong() > 0L) {
                expiresAt = now + dur.getAsLong();
                reason = space > 0 ? trimmed.substring(space + 1).trim() : null;
            } else {
                reason = trimmed;
            }
        }
        String safeReason = (reason == null || reason.isBlank()) ? EssentialsConfig.get().defaultJailReason() : reason;
        String finalName = onlineOpt.map(p -> p.getGameProfile().getName()).orElse(targetName);
        JailService.jailPlayer(source.getServer(), targetUuid, finalName, normalizedJail, actorUuid, actorName, safeReason, expiresAt);

        String durationLabel = PunishmentService.formatDurationLabel(expiresAt, now);
        String msg = LocaleConfig.render(locale.jailBroadcast(), Map.of(
                "actor", actorName,
                "target", finalName,
                "jail", normalizedJail,
                "duration", durationLabel,
                "reason", safeReason
        ));
        PunishmentService.broadcastIfEnabled(msg);
        CommandHelper.sendSuccess(source, msg);
        return 1;
    }

    private static int executeUnjail(CommandSourceStack source, String targetName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<UUID> targetUuidOpt = HomeService.resolvePlayerUuid(source.getServer(), targetName);
        if (targetUuidOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.unknownPlayer(), Map.of("player", targetName))));
            return 0;
        }
        String actorName = source.getEntity() instanceof ServerPlayer sp ? sp.getGameProfile().getName() : "Console";
        JailService.unjailPlayer(source.getServer(), targetUuidOpt.get(), targetName, actorName);
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.jailReleased(), Map.of("target", targetName))));
        return 1;
    }
}
