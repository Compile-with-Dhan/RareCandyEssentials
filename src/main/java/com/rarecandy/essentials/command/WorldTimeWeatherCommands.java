package com.rarecandy.essentials.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.service.DiagnosticsAndWorldService;
import com.rarecandy.essentials.service.WorldTimeWeatherService;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import com.rarecandy.rarecandyapi.player.PlayerUtil;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;

public final class WorldTimeWeatherCommands {

    private WorldTimeWeatherCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        boolean overrideVanilla = EssentialsConfig.get().overrideVanillaWorld();

        registerTimeTree(dispatcher, "etime");
        if (overrideVanilla) {
            registerTimeTree(dispatcher, "time");
        }
        registerFixedTime(dispatcher, "day", 1000L);
        registerFixedTime(dispatcher, "night", 13000L);

        registerWeatherTree(dispatcher, "eweather");
        if (overrideVanilla) {
            registerWeatherTree(dispatcher, "weather");
        }
        registerFixedWeather(dispatcher, "sun", WorldTimeWeatherService.WeatherType.CLEAR);
        registerFixedWeather(dispatcher, "rain", WorldTimeWeatherService.WeatherType.RAIN);
        registerFixedWeather(dispatcher, "thunder", WorldTimeWeatherService.WeatherType.THUNDER);

        dispatcher.register(Commands.literal("ptime")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_PTIME))
                .then(Commands.literal("reset")
                        .executes(ctx -> executePtimeReset(ctx.getSource(), null))
                        .then(Commands.argument("player", StringArgumentType.word())
                                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_PTIME_OTHERS))
                                .suggests(CommandHelper.suggestOnlinePlayers())
                                .executes(ctx -> executePtimeReset(ctx.getSource(), StringArgumentType.getString(ctx, "player")))))
                .then(Commands.argument("value", StringArgumentType.word())
                        .suggests(CommandHelper.suggest(List.of("day", "noon", "sunset", "night", "midnight", "sunrise", "@day", "@noon", "@night", "reset")))
                        .executes(ctx -> executePtimeSet(ctx.getSource(), StringArgumentType.getString(ctx, "value"), null))
                        .then(Commands.argument("player", StringArgumentType.word())
                                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_PTIME_OTHERS))
                                .suggests(CommandHelper.suggestOnlinePlayers())
                                .executes(ctx -> executePtimeSet(ctx.getSource(),
                                        StringArgumentType.getString(ctx, "value"),
                                        StringArgumentType.getString(ctx, "player"))))));

        dispatcher.register(Commands.literal("pweather")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_PWEATHER))
                .then(Commands.literal("reset")
                        .executes(ctx -> executePweatherReset(ctx.getSource(), null))
                        .then(Commands.argument("player", StringArgumentType.word())
                                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_PWEATHER_OTHERS))
                                .suggests(CommandHelper.suggestOnlinePlayers())
                                .executes(ctx -> executePweatherReset(ctx.getSource(), StringArgumentType.getString(ctx, "player")))))
                .then(Commands.argument("weather", StringArgumentType.word())
                        .suggests(CommandHelper.suggest(List.of("clear", "sun", "rain", "storm", "thunder", "reset")))
                        .executes(ctx -> executePweatherSet(ctx.getSource(), StringArgumentType.getString(ctx, "weather"), null))
                        .then(Commands.argument("player", StringArgumentType.word())
                                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_PWEATHER_OTHERS))
                                .suggests(CommandHelper.suggestOnlinePlayers())
                                .executes(ctx -> executePweatherSet(ctx.getSource(),
                                        StringArgumentType.getString(ctx, "weather"),
                                        StringArgumentType.getString(ctx, "player"))))));
    }

    private static void registerTimeTree(CommandDispatcher<CommandSourceStack> dispatcher, String literal) {
        dispatcher.register(Commands.literal(literal)
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_TIME))
                .then(Commands.argument("value", StringArgumentType.word())
                        .suggests(CommandHelper.suggest(List.of("day", "noon", "sunset", "night", "midnight", "sunrise")))
                        .executes(ctx -> executeTime(ctx.getSource(), StringArgumentType.getString(ctx, "value"), null))
                        .then(Commands.argument("world", StringArgumentType.word())
                                .executes(ctx -> executeTime(ctx.getSource(),
                                        StringArgumentType.getString(ctx, "value"),
                                        StringArgumentType.getString(ctx, "world"))))));
    }

    private static void registerFixedTime(CommandDispatcher<CommandSourceStack> dispatcher, String literal, long ticks) {
        dispatcher.register(Commands.literal(literal)
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_TIME))
                .executes(ctx -> applyWorldTime(ctx.getSource(), ticks, null))
                .then(Commands.argument("world", StringArgumentType.word())
                        .executes(ctx -> applyWorldTime(ctx.getSource(), ticks, StringArgumentType.getString(ctx, "world")))));
    }

    private static void registerWeatherTree(CommandDispatcher<CommandSourceStack> dispatcher, String literal) {
        dispatcher.register(Commands.literal(literal)
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_WEATHER))
                .then(Commands.argument("type", StringArgumentType.word())
                        .suggests(CommandHelper.suggest(List.of("clear", "sun", "rain", "storm", "thunder")))
                        .executes(ctx -> executeWeather(ctx.getSource(), StringArgumentType.getString(ctx, "type"), 600, null))
                        .then(Commands.argument("durationSeconds", IntegerArgumentType.integer(1, 86400))
                                .executes(ctx -> executeWeather(ctx.getSource(),
                                        StringArgumentType.getString(ctx, "type"),
                                        IntegerArgumentType.getInteger(ctx, "durationSeconds"),
                                        null))
                                .then(Commands.argument("world", StringArgumentType.word())
                                        .executes(ctx -> executeWeather(ctx.getSource(),
                                                StringArgumentType.getString(ctx, "type"),
                                                IntegerArgumentType.getInteger(ctx, "durationSeconds"),
                                                StringArgumentType.getString(ctx, "world")))))));
    }

    private static void registerFixedWeather(CommandDispatcher<CommandSourceStack> dispatcher, String literal, WorldTimeWeatherService.WeatherType type) {
        dispatcher.register(Commands.literal(literal)
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_WEATHER))
                .executes(ctx -> applyWorldWeather(ctx.getSource(), type, 600, null))
                .then(Commands.argument("durationSeconds", IntegerArgumentType.integer(1, 86400))
                        .executes(ctx -> applyWorldWeather(ctx.getSource(), type, IntegerArgumentType.getInteger(ctx, "durationSeconds"), null))));
    }

    private static int executeTime(CommandSourceStack source, String rawValue, String rawWorld) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        OptionalLong ticks = WorldTimeWeatherService.parseTimeTicks(rawValue);
        if (ticks.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cInvalid time value '" + rawValue + "'."));
            return 0;
        }
        return applyWorldTime(source, ticks.getAsLong(), rawWorld);
    }

    private static int applyWorldTime(CommandSourceStack source, long ticks, String rawWorld) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        ServerLevel level = resolveLevelOrError(source, rawWorld);
        if (level == null) {
            return 0;
        }
        WorldTimeWeatherService.setWorldTime(level, ticks);
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.worldTimeSet(), Map.of(
                "world", level.dimension().location().toString(),
                "time", String.valueOf(ticks)
        ))));
        return 1;
    }

    private static int executeWeather(CommandSourceStack source, String rawType, int durationSeconds, String rawWorld) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<WorldTimeWeatherService.WeatherType> typeOpt = WorldTimeWeatherService.parseWeather(rawType);
        if (typeOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cInvalid weather type '" + rawType + "'."));
            return 0;
        }
        return applyWorldWeather(source, typeOpt.get(), durationSeconds, rawWorld);
    }

    private static int applyWorldWeather(CommandSourceStack source, WorldTimeWeatherService.WeatherType type, int durationSeconds, String rawWorld) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        ServerLevel level = resolveLevelOrError(source, rawWorld);
        if (level == null) {
            return 0;
        }
        WorldTimeWeatherService.setWorldWeather(level, type, durationSeconds);
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.worldWeatherSet(), Map.of(
                "world", level.dimension().location().toString(),
                "weather", type.name().toLowerCase()
        ))));
        return 1;
    }

    private static int executePtimeSet(CommandSourceStack source, String rawValue, String targetName) {
        if ("reset".equalsIgnoreCase(rawValue)) {
            return executePtimeReset(source, targetName);
        }
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<WorldTimeWeatherService.PersonalTimeState> parsed = WorldTimeWeatherService.parsePersonalTime(rawValue);
        if (parsed.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cInvalid personal time '" + rawValue + "'."));
            return 0;
        }
        Optional<ServerPlayer> targetOpt = resolveTarget(source, targetName);
        if (targetOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer target = targetOpt.get();
        WorldTimeWeatherService.PersonalTimeState state = parsed.get();
        WorldTimeWeatherService.setPersonalTime(target, state);
        String label = (state.fixed() ? "@" : "+") + state.ticks();
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.ptimeSet(), Map.of(
                "player", target.getGameProfile().getName(),
                "time", label
        ))));
        return 1;
    }

    private static int executePtimeReset(CommandSourceStack source, String targetName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> targetOpt = resolveTarget(source, targetName);
        if (targetOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer target = targetOpt.get();
        WorldTimeWeatherService.resetPersonalTime(target);
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.ptimeReset(), Map.of("player", target.getGameProfile().getName()))));
        return 1;
    }

    private static int executePweatherSet(CommandSourceStack source, String rawWeather, String targetName) {
        if ("reset".equalsIgnoreCase(rawWeather)) {
            return executePweatherReset(source, targetName);
        }
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<WorldTimeWeatherService.WeatherType> parsed = WorldTimeWeatherService.parseWeather(rawWeather);
        if (parsed.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cInvalid personal weather '" + rawWeather + "'."));
            return 0;
        }
        Optional<ServerPlayer> targetOpt = resolveTarget(source, targetName);
        if (targetOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer target = targetOpt.get();
        WorldTimeWeatherService.setPersonalWeather(target, parsed.get());
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.pweatherSet(), Map.of(
                "player", target.getGameProfile().getName(),
                "weather", parsed.get().name().toLowerCase()
        ))));
        return 1;
    }

    private static int executePweatherReset(CommandSourceStack source, String targetName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> targetOpt = resolveTarget(source, targetName);
        if (targetOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer target = targetOpt.get();
        WorldTimeWeatherService.resetPersonalWeather(target);
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.pweatherReset(), Map.of("player", target.getGameProfile().getName()))));
        return 1;
    }

    private static ServerLevel resolveLevelOrError(CommandSourceStack source, String rawWorld) {
        if (rawWorld == null || rawWorld.isBlank()) {
            return source.getLevel();
        }
        Optional<ServerLevel> opt = DiagnosticsAndWorldService.resolveWorld(source.getServer(), rawWorld);
        if (opt.isEmpty()) {
            LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.worldNotFound(), Map.of("world", rawWorld))));
            return null;
        }
        return opt.get();
    }

    private static Optional<ServerPlayer> resolveTarget(CommandSourceStack source, String targetName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        if (targetName == null) {
            return CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        }
        Optional<ServerPlayer> opt = PlayerUtil.resolveOnline(source.getServer(), targetName);
        if (opt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.unknownPlayer(), Map.of("player", targetName))));
        }
        return opt;
    }
}
