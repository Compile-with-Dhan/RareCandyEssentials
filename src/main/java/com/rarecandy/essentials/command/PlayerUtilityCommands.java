package com.rarecandy.essentials.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.service.PlayerUtilityService;
import com.rarecandy.essentials.util.PlayerLookupService;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import com.rarecandy.rarecandyapi.player.PlayerUtil;
import com.rarecandy.rarecandyapi.util.TimeUtil;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.level.GameType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;

public final class PlayerUtilityCommands {

    private PlayerUtilityCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        boolean overrideVanilla = EssentialsConfig.get().overrideVanillaUtility();

        dispatcher.register(Commands.literal("heal")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_HEAL))
                .executes(ctx -> executeHeal(ctx.getSource(), null))
                .then(Commands.argument("player", StringArgumentType.word())
                        .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_HEAL_OTHERS))
                        .suggests(CommandHelper.suggestOnlinePlayers())
                        .executes(ctx -> executeHeal(ctx.getSource(), StringArgumentType.getString(ctx, "player")))));

        dispatcher.register(Commands.literal("feed")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_FEED))
                .executes(ctx -> executeFeed(ctx.getSource(), null))
                .then(Commands.argument("player", StringArgumentType.word())
                        .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_FEED_OTHERS))
                        .suggests(CommandHelper.suggestOnlinePlayers())
                        .executes(ctx -> executeFeed(ctx.getSource(), StringArgumentType.getString(ctx, "player")))));

        dispatcher.register(Commands.literal("fly")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_FLY))
                .executes(ctx -> executeFly(ctx.getSource(), null, null))
                .then(Commands.literal("on").executes(ctx -> executeFly(ctx.getSource(), null, true)))
                .then(Commands.literal("off").executes(ctx -> executeFly(ctx.getSource(), null, false)))
                .then(Commands.argument("player", StringArgumentType.word())
                        .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_FLY_OTHERS))
                        .suggests(CommandHelper.suggestOnlinePlayers())
                        .executes(ctx -> executeFly(ctx.getSource(), StringArgumentType.getString(ctx, "player"), null))));

        dispatcher.register(Commands.literal("god")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_GOD))
                .executes(ctx -> executeGod(ctx.getSource(), null, null))
                .then(Commands.literal("on").executes(ctx -> executeGod(ctx.getSource(), null, true)))
                .then(Commands.literal("off").executes(ctx -> executeGod(ctx.getSource(), null, false)))
                .then(Commands.argument("player", StringArgumentType.word())
                        .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_GOD_OTHERS))
                        .suggests(CommandHelper.suggestOnlinePlayers())
                        .executes(ctx -> executeGod(ctx.getSource(), StringArgumentType.getString(ctx, "player"), null))));

        dispatcher.register(Commands.literal("speed")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_SPEED))
                .then(Commands.argument("value", DoubleArgumentType.doubleArg(0.0, 100.0))
                        .executes(ctx -> executeSpeed(ctx.getSource(), DoubleArgumentType.getDouble(ctx, "value"), null, null)))
                .then(Commands.literal("walk")
                        .then(Commands.argument("value", DoubleArgumentType.doubleArg(0.0, 100.0))
                                .executes(ctx -> executeSpeed(ctx.getSource(), DoubleArgumentType.getDouble(ctx, "value"), false, null))))
                .then(Commands.literal("fly")
                        .then(Commands.argument("value", DoubleArgumentType.doubleArg(0.0, 100.0))
                                .executes(ctx -> executeSpeed(ctx.getSource(), DoubleArgumentType.getDouble(ctx, "value"), true, null)))));

        registerGamemodeTree(dispatcher, "egamemode");
        if (overrideVanilla) {
            registerGamemodeTree(dispatcher, "gamemode");
        }
        registerGamemodeShortcut(dispatcher, "gms", GameType.SURVIVAL);
        registerGamemodeShortcut(dispatcher, "gmc", GameType.CREATIVE);
        registerGamemodeShortcut(dispatcher, "gma", GameType.ADVENTURE);
        registerGamemodeShortcut(dispatcher, "gmsp", GameType.SPECTATOR);

        dispatcher.register(Commands.literal("ext")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_EXT))
                .executes(ctx -> executeExt(ctx.getSource(), null))
                .then(Commands.argument("player", StringArgumentType.word())
                        .suggests(CommandHelper.suggestOnlinePlayers())
                        .executes(ctx -> executeExt(ctx.getSource(), StringArgumentType.getString(ctx, "player")))));

        dispatcher.register(Commands.literal("burn")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_BURN))
                .then(Commands.argument("player", StringArgumentType.word())
                        .suggests(CommandHelper.suggestOnlinePlayers())
                        .then(Commands.argument("seconds", StringArgumentType.word())
                                .executes(ctx -> executeBurn(ctx.getSource(),
                                        StringArgumentType.getString(ctx, "player"),
                                        StringArgumentType.getString(ctx, "seconds"))))));

        registerExpTree(dispatcher, "eexp");
        if (overrideVanilla) {
            registerExpTree(dispatcher, "xp");
        }

        dispatcher.register(Commands.literal("rest")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_REST))
                .executes(ctx -> executeRest(ctx.getSource(), null))
                .then(Commands.argument("player", StringArgumentType.word())
                        .suggests(CommandHelper.suggestOnlinePlayers())
                        .executes(ctx -> executeRest(ctx.getSource(), StringArgumentType.getString(ctx, "player")))));
    }

    private static void registerGamemodeTree(CommandDispatcher<CommandSourceStack> dispatcher, String literal) {
        dispatcher.register(Commands.literal(literal)
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_GAMEMODE))
                .then(Commands.argument("mode", StringArgumentType.word())
                        .suggests(CommandHelper.suggest(List.of("survival", "creative", "adventure", "spectator", "0", "1", "2", "3")))
                        .executes(ctx -> executeGamemode(ctx.getSource(), StringArgumentType.getString(ctx, "mode"), null))
                        .then(Commands.argument("player", StringArgumentType.word())
                                .suggests(CommandHelper.suggestOnlinePlayers())
                                .executes(ctx -> executeGamemode(ctx.getSource(),
                                        StringArgumentType.getString(ctx, "mode"),
                                        StringArgumentType.getString(ctx, "player"))))));
    }

    private static void registerGamemodeShortcut(CommandDispatcher<CommandSourceStack> dispatcher, String literal, GameType mode) {
        dispatcher.register(Commands.literal(literal)
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_GAMEMODE))
                .executes(ctx -> applyGamemode(ctx.getSource(), mode, null))
                .then(Commands.argument("player", StringArgumentType.word())
                        .suggests(CommandHelper.suggestOnlinePlayers())
                        .executes(ctx -> applyGamemode(ctx.getSource(), mode, StringArgumentType.getString(ctx, "player")))));
    }

    private static void registerExpTree(CommandDispatcher<CommandSourceStack> dispatcher, String literal) {
        dispatcher.register(Commands.literal(literal)
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_EXP))
                .executes(ctx -> executeExpShow(ctx.getSource(), null))
                .then(Commands.literal("show")
                        .executes(ctx -> executeExpShow(ctx.getSource(), null))
                        .then(Commands.argument("player", StringArgumentType.word())
                                .suggests(CommandHelper.suggestOnlinePlayers())
                                .executes(ctx -> executeExpShow(ctx.getSource(), StringArgumentType.getString(ctx, "player")))))
                .then(Commands.literal("set")
                        .then(Commands.argument("player", StringArgumentType.word())
                                .suggests(CommandHelper.suggestOnlinePlayers())
                                .then(Commands.argument("amount", StringArgumentType.word())
                                        .executes(ctx -> executeExpModify(ctx.getSource(),
                                                StringArgumentType.getString(ctx, "player"),
                                                StringArgumentType.getString(ctx, "amount"),
                                                "set")))))
                .then(Commands.literal("give")
                        .then(Commands.argument("player", StringArgumentType.word())
                                .suggests(CommandHelper.suggestOnlinePlayers())
                                .then(Commands.argument("amount", StringArgumentType.word())
                                        .executes(ctx -> executeExpModify(ctx.getSource(),
                                                StringArgumentType.getString(ctx, "player"),
                                                StringArgumentType.getString(ctx, "amount"),
                                                "give")))))
                .then(Commands.literal("take")
                        .then(Commands.argument("player", StringArgumentType.word())
                                .suggests(CommandHelper.suggestOnlinePlayers())
                                .then(Commands.argument("amount", StringArgumentType.word())
                                        .executes(ctx -> executeExpModify(ctx.getSource(),
                                                StringArgumentType.getString(ctx, "player"),
                                                StringArgumentType.getString(ctx, "amount"),
                                                "take"))))));
    }

    private static int executeHeal(CommandSourceStack source, String targetName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> targetOpt = resolveTarget(source, targetName);
        if (targetOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer target = targetOpt.get();
        if (targetName == null) {
            boolean bypass = EssentialsPermissions.hasBypass(target, EssentialsPermissions.BYPASS_HEAL_COOLDOWN);
            long rem = PlayerUtilityService.checkAndApplyHealCooldown(target.getUUID(), bypass);
            if (rem > 0L) {
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                        LocaleConfig.render(locale.utilityCooldown(), Map.of("remaining", TimeUtil.formatDuration(rem)))));
                return 0;
            }
        }
        target.setHealth(target.getMaxHealth());
        target.getFoodData().setFoodLevel(20);
        target.getFoodData().setSaturation(20.0f);
        target.getFoodData().setExhaustion(0.0f);
        target.clearFire();
        if (EssentialsConfig.get().healClearsNegativeEffects()) {
            List<net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>> toRemove = new ArrayList<>();
            for (MobEffectInstance inst : target.getActiveEffects()) {
                if (inst.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) {
                    toRemove.add(inst.getEffect());
                }
            }
            for (net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect : toRemove) {
                target.removeEffect(effect);
            }
        }
        if (targetName == null) {
            CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, locale.healSelf()));
        } else {
            CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.healOther(), Map.of("player", target.getGameProfile().getName()))));
            CommandHelper.sendSuccess(target.createCommandSourceStack(), LocaleConfig.withPrefix(locale, locale.healSelf()));
        }
        return 1;
    }

    private static int executeFeed(CommandSourceStack source, String targetName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> targetOpt = resolveTarget(source, targetName);
        if (targetOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer target = targetOpt.get();
        if (targetName == null) {
            boolean bypass = EssentialsPermissions.hasBypass(target, EssentialsPermissions.BYPASS_FEED_COOLDOWN);
            long rem = PlayerUtilityService.checkAndApplyFeedCooldown(target.getUUID(), bypass);
            if (rem > 0L) {
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                        LocaleConfig.render(locale.utilityCooldown(), Map.of("remaining", TimeUtil.formatDuration(rem)))));
                return 0;
            }
        }
        target.getFoodData().setFoodLevel(20);
        target.getFoodData().setSaturation(20.0f);
        target.getFoodData().setExhaustion(0.0f);
        if (targetName == null) {
            CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, locale.feedSelf()));
        } else {
            CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.feedOther(), Map.of("player", target.getGameProfile().getName()))));
            CommandHelper.sendSuccess(target.createCommandSourceStack(), LocaleConfig.withPrefix(locale, locale.feedSelf()));
        }
        return 1;
    }

    private static int executeFly(CommandSourceStack source, String targetName, Boolean forcedState) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> targetOpt = resolveTarget(source, targetName);
        if (targetOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer target = targetOpt.get();
        boolean next = forcedState != null ? forcedState : !PlayerUtilityService.getOrCreate(target.getUUID()).isFlyEnabled();
        PlayerUtilityService.setFly(target, next);
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.flyToggle(), Map.of(
                "player", target.getGameProfile().getName(),
                "state", next ? "enabled" : "disabled"
        ))));
        return 1;
    }

    private static int executeGod(CommandSourceStack source, String targetName, Boolean forcedState) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> targetOpt = resolveTarget(source, targetName);
        if (targetOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer target = targetOpt.get();
        boolean next = forcedState != null ? forcedState : !PlayerUtilityService.isGodMode(target.getUUID());
        PlayerUtilityService.setGodMode(target.getUUID(), next);
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.godToggle(), Map.of(
                "player", target.getGameProfile().getName(),
                "state", next ? "enabled" : "disabled"
        ))));
        return 1;
    }

    private static int executeSpeed(CommandSourceStack source, double value, Boolean forcedFly, String targetName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> targetOpt = resolveTarget(source, targetName);
        if (targetOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer target = targetOpt.get();
        boolean isFly = forcedFly != null ? forcedFly : target.getAbilities().flying;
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

    private static int executeGamemode(CommandSourceStack source, String rawMode, String targetName) {
        String lower = rawMode.trim().toLowerCase(Locale.ROOT);
        GameType mode = switch (lower) {
            case "0", "s", "survival" -> GameType.SURVIVAL;
            case "1", "c", "creative" -> GameType.CREATIVE;
            case "2", "a", "adventure" -> GameType.ADVENTURE;
            case "3", "sp", "spectator" -> GameType.SPECTATOR;
            default -> null;
        };
        if (mode == null) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(LocaleConfig.get(), "&cUnknown gamemode '" + rawMode + "'."));
            return 0;
        }
        return applyGamemode(source, mode, targetName);
    }

    private static int applyGamemode(CommandSourceStack source, GameType mode, String targetName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> targetOpt = resolveTarget(source, targetName);
        if (targetOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer target = targetOpt.get();
        target.setGameMode(mode);
        PlayerUtilityService.applyFlyAndSpeeds(target, PlayerUtilityService.getOrCreate(target.getUUID()));
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.gamemodeSet(), Map.of(
                "player", target.getGameProfile().getName(),
                "mode", mode.getName()
        ))));
        return 1;
    }

    private static int executeExt(CommandSourceStack source, String targetName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> targetOpt = resolveTarget(source, targetName);
        if (targetOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer target = targetOpt.get();
        target.clearFire();
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.extDone(), Map.of("player", target.getGameProfile().getName()))));
        return 1;
    }

    private static int executeBurn(CommandSourceStack source, String targetName, String rawDuration) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> targetOpt = PlayerUtil.resolveOnline(source.getServer(), targetName);
        if (targetOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.unknownPlayer(), Map.of("player", targetName))));
            return 0;
        }
        OptionalLong parsed = TimeUtil.parseDurationSeconds(rawDuration);
        if (parsed.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.invalidDuration(), Map.of("input", rawDuration))));
            return 0;
        }
        long seconds = Math.max(1L, Math.min(3600L, parsed.getAsLong()));
        ServerPlayer target = targetOpt.get();
        target.igniteForSeconds((float) seconds);
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.burnDone(), Map.of(
                "player", target.getGameProfile().getName(),
                "seconds", String.valueOf(seconds)
        ))));
        return 1;
    }

    private static int executeExpShow(CommandSourceStack source, String targetName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> targetOpt = resolveTarget(source, targetName);
        if (targetOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer target = targetOpt.get();
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.expUpdated(), Map.of(
                "player", target.getGameProfile().getName(),
                "level", String.valueOf(target.experienceLevel),
                "total", String.valueOf(target.totalExperience)
        ))));
        return 1;
    }

    private static int executeExpModify(CommandSourceStack source, String targetName, String rawAmount, String action) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> targetOpt = PlayerUtil.resolveOnline(source.getServer(), targetName);
        if (targetOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.unknownPlayer(), Map.of("player", targetName))));
            return 0;
        }
        boolean isLevels = rawAmount.endsWith("L") || rawAmount.endsWith("l");
        String numPart = isLevels ? rawAmount.substring(0, rawAmount.length() - 1) : rawAmount;
        int amount;
        try {
            amount = Integer.parseInt(numPart);
        } catch (NumberFormatException ex) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cInvalid XP amount '" + rawAmount + "'."));
            return 0;
        }
        if (amount < 0) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cXP amount must be non-negative."));
            return 0;
        }
        ServerPlayer target = targetOpt.get();
        switch (action) {
            case "set" -> {
                if (isLevels) {
                    target.setExperienceLevels(amount);
                } else {
                    target.setExperiencePoints(amount);
                }
            }
            case "give" -> {
                if (isLevels) {
                    target.giveExperienceLevels(amount);
                } else {
                    target.giveExperiencePoints(amount);
                }
            }
            case "take" -> {
                if (isLevels) {
                    target.giveExperienceLevels(-amount);
                } else {
                    target.giveExperiencePoints(-amount);
                }
            }
            default -> {
                return 0;
            }
        }
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.expUpdated(), Map.of(
                "player", target.getGameProfile().getName(),
                "level", String.valueOf(target.experienceLevel),
                "total", String.valueOf(target.totalExperience)
        ))));
        return 1;
    }

    private static int executeRest(CommandSourceStack source, String targetName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> targetOpt = resolveTarget(source, targetName);
        if (targetOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer target = targetOpt.get();
        target.resetStat(Stats.CUSTOM.get(Stats.TIME_SINCE_REST));
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.restDone(), Map.of("player", target.getGameProfile().getName()))));
        return 1;
    }

    private static Optional<ServerPlayer> resolveTarget(CommandSourceStack source, String targetName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        if (targetName == null) {
            return CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        }
        PlayerLookupService.LookupResult lookup = PlayerLookupService.resolveOnlineOnly(source.getServer(), targetName);
        if (lookup.isAmbiguous()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(
                    locale.player_lookup_ambiguous(),
                    Map.of("input", targetName, "matches", PlayerLookupService.formatMatches(lookup.ambiguousMatches())))));
            return Optional.empty();
        }
        if (lookup.isNeverJoined()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.player_never_joined(), Map.of("player", targetName))));
            return Optional.empty();
        }
        ServerPlayer online = lookup.isOnline() ? source.getServer().getPlayerList().getPlayer(lookup.uuid()) : null;
        if (online == null) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.unknownPlayer(), Map.of("player", lookup.name()))));
            return Optional.empty();
        }
        return Optional.of(online);
    }
}
