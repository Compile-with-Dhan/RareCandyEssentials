package com.rarecandy.essentials.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.service.EssentialsSignService;
import com.rarecandy.essentials.service.IgnoreService;
import com.rarecandy.essentials.service.PlayerUtilityService;
import com.rarecandy.essentials.service.StaffChatAndBroadcastService;
import com.rarecandy.essentials.service.TeleportService;
import com.rarecandy.essentials.service.TpaService;
import com.rarecandy.essentials.service.VanishService;
import com.rarecandy.essentials.storage.EssentialsDatabase;
import com.rarecandy.essentials.storage.StoredLocation;
import com.rarecandy.essentials.storage.UserData;
import com.rarecandy.essentials.storage.UserRepository;
import com.rarecandy.essentials.util.PlayerLookupService;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import com.rarecandy.rarecandyapi.player.PlayerUtil;
import com.rarecandy.rarecandyapi.scheduler.Scheduler;
import com.rarecandy.rarecandyapi.text.MessageUtil;
import com.rarecandy.rarecandyapi.text.TextBuilder;
import com.rarecandy.rarecandyapi.util.ColorUtils;
import com.rarecandy.rarecandyapi.util.TimeUtil;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class CutoverAndParityCommands {

    private CutoverAndParityCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();

        if (config.staffChatEnabled() && config.isModuleEnabled("chat")) {
            for (String alias : List.of("staffchat", "sc")) {
                dispatcher.register(Commands.literal(alias)
                        .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_STAFFCHAT))
                        .executes(ctx -> executeStaffChatToggle(ctx.getSource()))
                        .then(Commands.argument("message", StringArgumentType.greedyString())
                                .executes(ctx -> executeStaffChatSend(ctx.getSource(), StringArgumentType.getString(ctx, "message")))));
            }
        }

        dispatcher.register(Commands.literal("playtime")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_PLAYTIME))
                .executes(ctx -> executePlaytime(ctx.getSource(), null))
                .then(Commands.argument("player", StringArgumentType.word())
                        .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_PLAYTIME_OTHERS))
                        .suggests(CommandHelper.suggestOnlinePlayers())
                        .executes(ctx -> executePlaytime(ctx.getSource(), StringArgumentType.getString(ctx, "player")))));

        if (config.isModuleEnabled("teleport")) {
            for (String alias : List.of("tpoff", "tpoffline")) {
                dispatcher.register(Commands.literal(alias)
                        .requires(src -> EssentialsPermissions.has(src, EssentialsPermissions.CMD_TPOFF)
                                || EssentialsPermissions.has(src, EssentialsPermissions.CMD_TPOFFLINE))
                        .then(Commands.argument("player", StringArgumentType.word())
                                .executes(ctx -> executeTpOffline(ctx.getSource(), StringArgumentType.getString(ctx, "player")))));
            }

            dispatcher.register(Commands.literal("tpaall")
                    .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_TPAALL))
                    .executes(ctx -> executeTpaAll(ctx.getSource())));

            dispatcher.register(Commands.literal("tpacancel")
                    .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_TPCANCEL))
                    .executes(ctx -> {
                        ctx.getSource().getServer().getCommands().performPrefixedCommand(ctx.getSource(), "tpcancel");
                        return 1;
                    }));
        }

        if (config.isModuleEnabled("chat")) {
            dispatcher.register(Commands.literal("esay")
                    .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_SAY))
                    .then(Commands.argument("message", StringArgumentType.greedyString())
                            .executes(ctx -> {
                                StaffChatAndBroadcastService.broadcastSay(
                                        ctx.getSource().getServer(),
                                        StringArgumentType.getString(ctx, "message"));
                                return 1;
                            })));
            if (config.overrideVanillaSay()) {
                dispatcher.register(Commands.literal("say")
                        .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_SAY))
                        .then(Commands.argument("message", StringArgumentType.greedyString())
                                .executes(ctx -> {
                                    StaffChatAndBroadcastService.broadcastSay(
                                            ctx.getSource().getServer(),
                                            StringArgumentType.getString(ctx, "message"));
                                    return 1;
                                })));
            }
        }

        dispatcher.register(Commands.literal("editsign")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_EDITSIGN))
                .then(Commands.argument("line", IntegerArgumentType.integer(1, 4))
                        .then(Commands.argument("text", StringArgumentType.greedyString())
                                .executes(ctx -> executeEditSign(
                                        ctx.getSource(),
                                        IntegerArgumentType.getInteger(ctx, "line"),
                                        StringArgumentType.getString(ctx, "text")
                                )))));

        if (config.isModuleEnabled("utility")) {
            for (String alias : List.of("nv", "nightvision")) {
                dispatcher.register(Commands.literal(alias)
                        .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_NIGHTVISION))
                        .executes(ctx -> executeNightVision(ctx.getSource(), null))
                        .then(Commands.argument("player", StringArgumentType.word())
                                .suggests(CommandHelper.suggestOnlinePlayers())
                                .executes(ctx -> executeNightVision(ctx.getSource(), StringArgumentType.getString(ctx, "player")))));
            }

            dispatcher.register(Commands.literal("flyspeed")
                    .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_SPEED))
                    .then(Commands.argument("value", DoubleArgumentType.doubleArg(0.0, 100.0))
                            .executes(ctx -> executeSpeedAlias(ctx.getSource(), DoubleArgumentType.getDouble(ctx, "value"), true))));

            dispatcher.register(Commands.literal("walkspeed")
                    .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_SPEED))
                    .then(Commands.argument("value", DoubleArgumentType.doubleArg(0.0, 100.0))
                            .executes(ctx -> executeSpeedAlias(ctx.getSource(), DoubleArgumentType.getDouble(ctx, "value"), false))));

            dispatcher.register(Commands.literal("head")
                    .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_SKULL))
                    .executes(ctx -> {
                        ctx.getSource().getServer().getCommands().performPrefixedCommand(ctx.getSource(), "skull");
                        return 1;
                    })
                    .then(Commands.argument("player", StringArgumentType.word())
                            .executes(ctx -> {
                                ctx.getSource().getServer().getCommands().performPrefixedCommand(
                                        ctx.getSource(), "skull " + StringArgumentType.getString(ctx, "player"));
                                return 1;
                            })));
        }

        if (config.isModuleEnabled("kits")) {
            dispatcher.register(Commands.literal("showkit")
                    .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_KIT))
                    .then(Commands.argument("name", StringArgumentType.word())
                            .executes(ctx -> {
                                ctx.getSource().getServer().getCommands().performPrefixedCommand(
                                        ctx.getSource(), "kit preview " + StringArgumentType.getString(ctx, "name"));
                                return 1;
                            })));
        }

        if (config.isModuleEnabled("moderation")) {
            dispatcher.register(Commands.literal("togglejail")
                    .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_JAIL))
                    .then(Commands.argument("args", StringArgumentType.greedyString())
                            .executes(ctx -> {
                                ctx.getSource().getServer().getCommands().performPrefixedCommand(
                                        ctx.getSource(), "jail " + StringArgumentType.getString(ctx, "args"));
                                return 1;
                            })));
        }
    }

    private static int executeStaffChatToggle(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        boolean enabled = StaffChatAndBroadcastService.toggleStaffChat(playerOpt.get().getUUID());
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                enabled ? locale.staff_chat_toggled_on() : locale.staff_chat_toggled_off()));
        return 1;
    }

    private static int executeStaffChatSend(CommandSourceStack source, String message) {
        ServerPlayer sender = source.getEntity() instanceof ServerPlayer sp ? sp : null;
        StaffChatAndBroadcastService.sendStaffChat(source.getServer(), sender, message);
        return 1;
    }

    private static int executePlaytime(CommandSourceStack source, String targetName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        long now = System.currentTimeMillis();
        if (targetName == null) {
            Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
            if (playerOpt.isEmpty()) {
                return 0;
            }
            long ms = UserRepository.getCached(playerOpt.get().getUUID()).map(u -> u.computeTotalPlaytimeMs(now)).orElse(0L);
            CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.playtimeSelf(), Map.of("duration", TimeUtil.formatDuration(ms)))));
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
        UUID uuid = lookup.uuid();
        String resolvedName = lookup.name();
        Optional<UserData> cached = UserRepository.getCached(uuid);
        if (cached.isPresent()) {
            long ms = cached.get().computeTotalPlaytimeMs(now);
            CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.playtimeOther(), Map.of(
                    "player", resolvedName,
                    "duration", TimeUtil.formatDuration(ms)
            ))));
            return 1;
        }
        EssentialsDatabase.loadUserAsync(uuid).thenAccept(res -> Scheduler.sync(() -> {
            LocaleConfig.LocaleSnapshot l = LocaleConfig.get();
            if (res.status() != EssentialsDatabase.LoadStatus.FOUND || res.userData() == null) {
                CommandHelper.sendError(source, LocaleConfig.withPrefix(l,
                        LocaleConfig.render(l.player_never_joined(), Map.of("player", targetName))));
                return;
            }
            long ms = res.userData().getPlaytimeMs();
            CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(l, LocaleConfig.render(l.playtimeOther(), Map.of(
                    "player", res.userData().getUsername(),
                    "duration", TimeUtil.formatDuration(ms)
            ))));
        }));
        return 1;
    }

    private static int executeTpOffline(CommandSourceStack source, String targetName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> selfOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (selfOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer staff = selfOpt.get();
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
        if (lookup.isOnline()) {
            ServerPlayer online = source.getServer().getPlayerList().getPlayer(lookup.uuid());
            if (online != null) {
                StoredLocation liveLoc = TeleportService.captureLocation(online);
                if (TeleportService.executeTeleportNow(staff, liveLoc, true, true, null)) {
                    CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.tpoff_success(), Map.of(
                            "player", online.getGameProfile().getName(),
                            "world", liveLoc.worldId(),
                            "x", String.valueOf((int) Math.floor(liveLoc.x())),
                            "y", String.valueOf((int) Math.floor(liveLoc.y())),
                            "z", String.valueOf((int) Math.floor(liveLoc.z()))
                    ))));
                }
                return 1;
            }
        }
        UUID targetUuid = lookup.uuid();
        String resolvedName = lookup.name();
        Scheduler.async(() -> {
            Optional<StoredLocation> locOpt = TeleportService.resolveOfflineLocation(source.getServer(), targetUuid);
            Scheduler.sync(() -> {
                if (staff.hasDisconnected()) {
                    return;
                }
                LocaleConfig.LocaleSnapshot l = LocaleConfig.get();
                if (locOpt.isEmpty()) {
                    CommandHelper.sendError(source, LocaleConfig.withPrefix(l,
                            LocaleConfig.render(l.tpoff_no_location(), Map.of("player", resolvedName))));
                    return;
                }
                StoredLocation loc = locOpt.get();
                if (TeleportService.executeTeleportNow(staff, loc, true, true, null)) {
                    CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(l, LocaleConfig.render(l.tpoff_success(), Map.of(
                            "player", resolvedName,
                            "world", loc.worldId(),
                            "x", String.valueOf((int) Math.floor(loc.x())),
                            "y", String.valueOf((int) Math.floor(loc.y())),
                            "z", String.valueOf((int) Math.floor(loc.z()))
                    ))));
                }
            });
        });
        return 1;
    }

    private static int executeTpaAll(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> senderOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (senderOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer sender = senderOpt.get();
        int sent = 0;
        int expireSec = EssentialsConfig.get().tpaExpireSeconds();
        long now = System.currentTimeMillis();
        for (ServerPlayer target : source.getServer().getPlayerList().getPlayers()) {
            if (target.getUUID().equals(sender.getUUID()) || VanishService.isVanished(target.getUUID())) {
                continue;
            }
            if (TpaService.isToggled(target.getUUID()) || IgnoreService.isIgnoring(target.getUUID(), sender.getUUID())) {
                continue;
            }
            TpaService.sendRequest(
                    sender.getUUID(),
                    sender.getGameProfile().getName(),
                    target.getUUID(),
                    target.getGameProfile().getName(),
                    TpaService.RequestType.TPA_HERE,
                    expireSec,
                    now
            );
            String prompt = LocaleConfig.render(locale.tpahereReceived(), Map.of("player", sender.getGameProfile().getName()));
            Component msg = TextBuilder.create()
                    .text(LocaleConfig.withPrefix(locale, prompt))
                    .text(locale.tpaButtonAccept())
                    .clickRunCommand("/tpaccept " + sender.getGameProfile().getName())
                    .hoverText("&aAccept teleport")
                    .text(" ")
                    .text(locale.tpaButtonDeny())
                    .clickRunCommand("/tpdeny " + sender.getGameProfile().getName())
                    .hoverText("&cDeny teleport")
                    .build();
            MessageUtil.send(target, msg);
            sent++;
        }
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.tpaAllSent(), Map.of("count", String.valueOf(sent)))));
        return 1;
    }

    private static int executeEditSign(CommandSourceStack source, int lineNumber, String rawText) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer player = playerOpt.get();
        ServerLevel level = player.serverLevel();
        Vec3 start = player.getEyePosition();
        Vec3 end = start.add(player.getLookAngle().scale(16.0));
        BlockHitResult hit = level.clip(new ClipContext(start, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        if (hit.getType() != HitResult.Type.BLOCK) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, locale.editSignNotFound()));
            return 0;
        }
        BlockPos pos = hit.getBlockPos();
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof SignBlockEntity sign)) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, locale.editSignNotFound()));
            return 0;
        }
        String worldId = level.dimension().location().toString();
        Optional<EssentialsDatabase.SignRow> regOpt = EssentialsSignService.getSign(worldId, pos);
        if (regOpt.isPresent() && !EssentialsPermissions.canBreakSign(player, regOpt.get().signType())) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, locale.editSignProtected()));
            return 0;
        }
        SignText front = sign.getFrontText();
        SignText updated = front.setMessage(lineNumber - 1, ColorUtils.format(rawText));
        sign.setText(updated, true);
        sign.setChanged();
        BlockState state = level.getBlockState(pos);
        level.sendBlockUpdated(pos, state, state, 3);
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.editSignDone(), Map.of("line", String.valueOf(lineNumber)))));
        return 1;
    }

    private static int executeNightVision(CommandSourceStack source, String targetName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        ServerPlayer target;
        if (targetName == null) {
            Optional<ServerPlayer> selfOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
            if (selfOpt.isEmpty()) {
                return 0;
            }
            target = selfOpt.get();
        } else {
            Optional<ServerPlayer> opt = PlayerUtil.resolveOnline(source.getServer(), targetName);
            if (opt.isEmpty()) {
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                        LocaleConfig.render(locale.unknownPlayer(), Map.of("player", targetName))));
                return 0;
            }
            target = opt.get();
        }
        boolean enabled;
        if (target.hasEffect(MobEffects.NIGHT_VISION)) {
            target.removeEffect(MobEffects.NIGHT_VISION);
            enabled = false;
        } else {
            target.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, -1, 0, false, false, false));
            enabled = true;
        }
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.nightVisionToggle(), Map.of(
                "player", target.getGameProfile().getName(),
                "state", enabled ? "enabled" : "disabled"
        ))));
        return 1;
    }

    private static int executeSpeedAlias(CommandSourceStack source, double value, boolean isFly) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> selfOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (selfOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer target = selfOpt.get();
        double max = EssentialsConfig.get().maxSpeedMultiplier();
        double clamped = Math.max(0.0, Math.min(max, value));
        PlayerUtilityService.setSpeed(target, clamped, isFly);
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.speedSet(), Map.of(
                "type", isFly ? "fly" : "walk",
                "player", target.getGameProfile().getName(),
                "value", String.format(Locale.ROOT, "%.2f", clamped)
        ))));
        return 1;
    }
}
