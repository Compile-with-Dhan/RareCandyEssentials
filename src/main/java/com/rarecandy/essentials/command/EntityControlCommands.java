package com.rarecandy.essentials.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.service.DiagnosticsAndWorldService;
import com.rarecandy.essentials.service.EntityControlService;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import com.rarecandy.rarecandyapi.player.PlayerUtil;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class EntityControlCommands {

    private EntityControlCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        boolean overrideVanilla = EssentialsConfig.get().overrideVanillaWorld();

        registerKill(dispatcher, "ekill");
        if (overrideVanilla) {
            registerKill(dispatcher, "kill");
        }

        dispatcher.register(Commands.literal("killall")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_KILLALL))
                .then(Commands.argument("target", StringArgumentType.word())
                        .suggests(CommandHelper.suggest(List.of("all", "hostile", "passive", "items", "arrows", "xp", "boats", "minecarts", "projectiles")))
                        .executes(ctx -> executeRemove(ctx.getSource(), StringArgumentType.getString(ctx, "target"), 0, null))
                        .then(Commands.argument("radius", IntegerArgumentType.integer(1, 1024))
                                .executes(ctx -> executeRemove(ctx.getSource(),
                                        StringArgumentType.getString(ctx, "target"),
                                        IntegerArgumentType.getInteger(ctx, "radius"),
                                        null))
                                .then(Commands.argument("world", StringArgumentType.word())
                                        .executes(ctx -> executeRemove(ctx.getSource(),
                                                StringArgumentType.getString(ctx, "target"),
                                                IntegerArgumentType.getInteger(ctx, "radius"),
                                                StringArgumentType.getString(ctx, "world")))))));

        dispatcher.register(Commands.literal("butcher")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_BUTCHER))
                .executes(ctx -> executeRemove(ctx.getSource(), "hostile", 0, null))
                .then(Commands.argument("radius", IntegerArgumentType.integer(1, 1024))
                        .executes(ctx -> executeRemove(ctx.getSource(), "hostile", IntegerArgumentType.getInteger(ctx, "radius"), null))));

        dispatcher.register(Commands.literal("remove")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_REMOVE))
                .then(Commands.argument("target", StringArgumentType.word())
                        .suggests(CommandHelper.suggest(List.of("drops", "arrows", "boats", "minecarts", "xp", "mobs", "all")))
                        .executes(ctx -> executeRemove(ctx.getSource(), StringArgumentType.getString(ctx, "target"), 0, null))
                        .then(Commands.argument("radius", IntegerArgumentType.integer(1, 1024))
                                .executes(ctx -> executeRemove(ctx.getSource(),
                                        StringArgumentType.getString(ctx, "target"),
                                        IntegerArgumentType.getInteger(ctx, "radius"),
                                        null))
                                .then(Commands.argument("world", StringArgumentType.word())
                                        .executes(ctx -> executeRemove(ctx.getSource(),
                                                StringArgumentType.getString(ctx, "target"),
                                                IntegerArgumentType.getInteger(ctx, "radius"),
                                                StringArgumentType.getString(ctx, "world")))))));

        dispatcher.register(Commands.literal("spawnmob")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_SPAWNMOB))
                .then(Commands.argument("entity", StringArgumentType.word())
                        .executes(ctx -> executeSpawnMob(ctx.getSource(), StringArgumentType.getString(ctx, "entity"), 1, null))
                        .then(Commands.argument("count", IntegerArgumentType.integer(1, 100))
                                .executes(ctx -> executeSpawnMob(ctx.getSource(),
                                        StringArgumentType.getString(ctx, "entity"),
                                        IntegerArgumentType.getInteger(ctx, "count"),
                                        null))
                                .then(Commands.argument("player", StringArgumentType.word())
                                        .suggests(CommandHelper.suggestOnlinePlayers())
                                        .executes(ctx -> executeSpawnMob(ctx.getSource(),
                                                StringArgumentType.getString(ctx, "entity"),
                                                IntegerArgumentType.getInteger(ctx, "count"),
                                                StringArgumentType.getString(ctx, "player")))))));

        for (String alias : List.of("lightning", "smite", "thor")) {
            dispatcher.register(Commands.literal(alias)
                    .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_LIGHTNING))
                    .executes(ctx -> executeLightning(ctx.getSource(), null))
                    .then(Commands.argument("player", StringArgumentType.word())
                            .suggests(CommandHelper.suggestOnlinePlayers())
                            .executes(ctx -> executeLightning(ctx.getSource(), StringArgumentType.getString(ctx, "player")))));
        }

        dispatcher.register(Commands.literal("fireball")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_FIREBALL))
                .executes(ctx -> executeFireball(ctx.getSource(), 1.2))
                .then(Commands.argument("speed", DoubleArgumentType.doubleArg(0.2, 3.0))
                        .executes(ctx -> executeFireball(ctx.getSource(), DoubleArgumentType.getDouble(ctx, "speed")))));

        dispatcher.register(Commands.literal("nuke")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_NUKE))
                .executes(ctx -> executeNuke(ctx.getSource(), null))
                .then(Commands.argument("player", StringArgumentType.word())
                        .suggests(CommandHelper.suggestOnlinePlayers())
                        .executes(ctx -> executeNuke(ctx.getSource(), StringArgumentType.getString(ctx, "player")))));

        dispatcher.register(Commands.literal("antioch")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_ANTIOCH))
                .executes(ctx -> executeAntioch(ctx.getSource())));

        dispatcher.register(Commands.literal("kittycannon")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_KITTYCANNON))
                .executes(ctx -> executeKittyCannon(ctx.getSource())));

        dispatcher.register(Commands.literal("beezooka")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_BEEZOOKA))
                .executes(ctx -> executeBeezooka(ctx.getSource())));

        dispatcher.register(Commands.literal("spawner")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_SPAWNER))
                .then(Commands.argument("entity", StringArgumentType.word())
                        .executes(ctx -> executeSpawner(ctx.getSource(), StringArgumentType.getString(ctx, "entity")))));

        registerTree(dispatcher, "tree", false);
        registerTree(dispatcher, "bigtree", true);

        dispatcher.register(Commands.literal("ice")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_ICE))
                .executes(ctx -> executeIce(ctx.getSource(), 6))
                .then(Commands.argument("radius", IntegerArgumentType.integer(1, 64))
                        .executes(ctx -> executeIce(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "radius")))));

        dispatcher.register(Commands.literal("snow")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_SNOW))
                .executes(ctx -> executeSnow(ctx.getSource(), 6))
                .then(Commands.argument("radius", IntegerArgumentType.integer(1, 64))
                        .executes(ctx -> executeSnow(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "radius")))));
    }

    private static void registerKill(CommandDispatcher<CommandSourceStack> dispatcher, String literal) {
        dispatcher.register(Commands.literal(literal)
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_KILL))
                .executes(ctx -> executeKill(ctx.getSource(), null))
                .then(Commands.argument("player", StringArgumentType.word())
                        .suggests(CommandHelper.suggestOnlinePlayers())
                        .executes(ctx -> executeKill(ctx.getSource(), StringArgumentType.getString(ctx, "player")))));
    }

    private static void registerTree(CommandDispatcher<CommandSourceStack> dispatcher, String literal, boolean big) {
        dispatcher.register(Commands.literal(literal)
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_TREE))
                .then(Commands.argument("type", StringArgumentType.word())
                        .suggests(CommandHelper.suggest(List.of("oak", "birch", "spruce", "pine", "jungle", "acacia", "dark_oak", "cherry", "mangrove", "azalea")))
                        .executes(ctx -> executeTree(ctx.getSource(), StringArgumentType.getString(ctx, "type"), big))));
    }

    private static int executeKill(CommandSourceStack source, String targetName) {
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
            if (source.getPlayer() != null
                    && !source.getPlayer().getUUID().equals(target.getUUID())
                    && EssentialsPermissions.hasBypass(target, EssentialsPermissions.KILL_EXEMPT)) {
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                        LocaleConfig.render(locale.killExempt(), Map.of("player", target.getGameProfile().getName()))));
                return 0;
            }
        }
        target.kill();
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.killDone(), Map.of("player", target.getGameProfile().getName()))));
        return 1;
    }

    private static int executeRemove(CommandSourceStack source, String target, int requestedRadius, String rawWorld) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        ServerLevel level;
        Vec3 origin = null;
        if (rawWorld != null && !rawWorld.isBlank()) {
            Optional<ServerLevel> opt = DiagnosticsAndWorldService.resolveWorld(source.getServer(), rawWorld);
            if (opt.isEmpty()) {
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                        LocaleConfig.render(locale.worldNotFound(), Map.of("world", rawWorld))));
                return 0;
            }
            level = opt.get();
        } else {
            level = source.getLevel();
            if (source.getPlayer() != null) {
                origin = source.getPlayer().position();
            }
        }
        double radius = requestedRadius > 0
                ? EntityControlService.clampRadius(requestedRadius, config.maxKillAllRadius())
                : (origin != null ? config.maxKillAllRadius() : -1.0);
        boolean allowPixelmonOverride = source.getPlayer() == null
                || EssentialsPermissions.hasBypass(source.getPlayer(), EssentialsPermissions.KILLALL_PIXELMON);
        EntityControlService.ProtectionPolicy policy =
                EntityControlService.ProtectionPolicy.fromConfig(config, allowPixelmonOverride);
        int removed = EntityControlService.removeMatching(level, origin, radius, target, policy);
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.killAllDone(), Map.of(
                "count", String.valueOf(removed),
                "target", target
        ))));
        return 1;
    }

    private static int executeSpawnMob(CommandSourceStack source, String rawEntity, int count, String targetName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<EntityType<?>> typeOpt = EntityControlService.resolveEntityType(rawEntity);
        if (typeOpt.isEmpty() || !typeOpt.get().canSummon()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.spawnMobInvalid(), Map.of("entity", rawEntity))));
            return 0;
        }
        ServerLevel level;
        Vec3 pos;
        if (targetName != null) {
            Optional<ServerPlayer> opt = PlayerUtil.resolveOnline(source.getServer(), targetName);
            if (opt.isEmpty()) {
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                        LocaleConfig.render(locale.unknownPlayer(), Map.of("player", targetName))));
                return 0;
            }
            level = opt.get().serverLevel();
            pos = opt.get().position();
        } else {
            Optional<ServerPlayer> selfOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
            if (selfOpt.isEmpty()) {
                return 0;
            }
            ServerPlayer player = selfOpt.get();
            level = player.serverLevel();
            Vec3 hit = EntityControlService.raycastBlockPos(player, 64);
            pos = hit != null ? hit : player.position();
        }
        int spawned = EntityControlService.spawnMobs(level, typeOpt.get(), pos, count);
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.spawnMobDone(), Map.of(
                "count", String.valueOf(spawned),
                "entity", rawEntity
        ))));
        return 1;
    }

    private static int executeLightning(CommandSourceStack source, String targetName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        if (targetName != null) {
            Optional<ServerPlayer> opt = PlayerUtil.resolveOnline(source.getServer(), targetName);
            if (opt.isEmpty()) {
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                        LocaleConfig.render(locale.unknownPlayer(), Map.of("player", targetName))));
                return 0;
            }
            ServerPlayer target = opt.get();
            EntityControlService.strikeLightning(target.serverLevel(), target.position(), false);
            CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.lightningDone(), Map.of("target", target.getGameProfile().getName()))));
            return 1;
        }
        Optional<ServerPlayer> selfOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (selfOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer player = selfOpt.get();
        Vec3 hit = EntityControlService.raycastBlockPos(player, 96);
        Vec3 pos = hit != null ? hit : player.position();
        EntityControlService.strikeLightning(player.serverLevel(), pos, false);
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.lightningDone(), Map.of("target", "target block"))));
        return 1;
    }

    private static int executeFireball(CommandSourceStack source, double speed) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> selfOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (selfOpt.isEmpty()) {
            return 0;
        }
        EntityControlService.launchFireball(selfOpt.get(), speed);
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, locale.fireballDone()));
        return 1;
    }

    private static int executeNuke(CommandSourceStack source, String targetName) {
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
        EntityControlService.spawnNuke(target.serverLevel(), target.position(), source.getPlayer());
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.nukeDone(), Map.of("target", target.getGameProfile().getName()))));
        return 1;
    }

    private static int executeAntioch(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> selfOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (selfOpt.isEmpty()) {
            return 0;
        }
        if (!EntityControlService.spawnAntioch(selfOpt.get())) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cLook at a block within 64 blocks."));
            return 0;
        }
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, locale.antiochDone()));
        return 1;
    }

    private static int executeKittyCannon(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> selfOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (selfOpt.isEmpty()) {
            return 0;
        }
        EntityControlService.launchKittyCannon(selfOpt.get());
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, locale.kittyCannonDone()));
        return 1;
    }

    private static int executeBeezooka(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> selfOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (selfOpt.isEmpty()) {
            return 0;
        }
        EntityControlService.launchBeezooka(selfOpt.get());
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, locale.beezookaDone()));
        return 1;
    }

    private static int executeSpawner(CommandSourceStack source, String rawEntity) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> selfOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (selfOpt.isEmpty()) {
            return 0;
        }
        Optional<EntityType<?>> typeOpt = EntityControlService.resolveEntityType(rawEntity);
        if (typeOpt.isEmpty() || !typeOpt.get().canSummon()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.spawnMobInvalid(), Map.of("entity", rawEntity))));
            return 0;
        }
        if (!EntityControlService.updateLookedAtSpawner(selfOpt.get(), typeOpt.get())) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, locale.spawnerNotFound()));
            return 0;
        }
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.spawnerSet(), Map.of("entity", rawEntity))));
        return 1;
    }

    private static int executeTree(CommandSourceStack source, String typeName, boolean big) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> selfOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (selfOpt.isEmpty()) {
            return 0;
        }
        boolean placed = EntityControlService.placeTree(selfOpt.get(), typeName, big);
        if (!placed) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.treeFailed(), Map.of("type", typeName))));
            return 0;
        }
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.treePlaced(), Map.of("type", typeName))));
        return 1;
    }

    private static int executeIce(CommandSourceStack source, int radius) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> selfOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (selfOpt.isEmpty()) {
            return 0;
        }
        int changed = EntityControlService.freezeWater(selfOpt.get(), radius);
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.iceDone(), Map.of("count", String.valueOf(changed)))));
        return 1;
    }

    private static int executeSnow(CommandSourceStack source, int radius) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> selfOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (selfOpt.isEmpty()) {
            return 0;
        }
        int changed = EntityControlService.coverSnow(selfOpt.get(), radius);
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.snowDone(), Map.of("count", String.valueOf(changed)))));
        return 1;
    }
}
