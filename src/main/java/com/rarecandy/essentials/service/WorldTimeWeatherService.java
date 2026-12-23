package com.rarecandy.essentials.service;

import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.Locale;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class WorldTimeWeatherService {

    public enum WeatherType {
        CLEAR,
        RAIN,
        THUNDER
    }

    public record PersonalTimeState(long ticks, boolean fixed) {
    }

    private static final ConcurrentHashMap<UUID, PersonalTimeState> PERSONAL_TIMES = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<UUID, WeatherType> PERSONAL_WEATHERS = new ConcurrentHashMap<>();

    private WorldTimeWeatherService() {
    }

    public static OptionalLong parseTimeTicks(String raw) {
        if (raw == null || raw.isBlank()) {
            return OptionalLong.empty();
        }
        String lower = raw.trim().toLowerCase(Locale.ROOT);
        return switch (lower) {
            case "day" -> OptionalLong.of(1000L);
            case "noon", "midday" -> OptionalLong.of(6000L);
            case "sunset", "dusk" -> OptionalLong.of(12000L);
            case "night" -> OptionalLong.of(13000L);
            case "midnight" -> OptionalLong.of(18000L);
            case "sunrise", "dawn" -> OptionalLong.of(23000L);
            default -> parseNonNegativeLong(lower);
        };
    }

    public static Optional<PersonalTimeState> parsePersonalTime(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        String trimmed = raw.trim();
        boolean fixed = trimmed.startsWith("@");
        String value = fixed ? trimmed.substring(1) : trimmed;
        OptionalLong parsed = parseTimeTicks(value);
        if (parsed.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new PersonalTimeState(parsed.getAsLong(), fixed));
    }

    public static Optional<WeatherType> parseWeather(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        return switch (raw.trim().toLowerCase(Locale.ROOT)) {
            case "clear", "sun", "sunny", "fair" -> Optional.of(WeatherType.CLEAR);
            case "rain", "downfall" -> Optional.of(WeatherType.RAIN);
            case "storm", "thunder", "thunderstorm" -> Optional.of(WeatherType.THUNDER);
            default -> Optional.empty();
        };
    }

    public static long computeEffectivePersonalTime(long worldDayTime, PersonalTimeState state) {
        if (state == null) {
            return worldDayTime;
        }
        if (state.fixed()) {
            return state.ticks();
        }
        return Math.floorMod(worldDayTime + state.ticks(), 24000L);
    }

    private static OptionalLong parseNonNegativeLong(String input) {
        try {
            long value = Long.parseLong(input);
            return value >= 0L ? OptionalLong.of(value) : OptionalLong.empty();
        } catch (NumberFormatException ex) {
            return OptionalLong.empty();
        }
    }

    public static void setWorldTime(ServerLevel level, long ticks) {
        if (level == null) {
            return;
        }
        level.setDayTime(ticks);
        for (ServerPlayer player : level.players()) {
            PersonalTimeState personal = PERSONAL_TIMES.get(player.getUUID());
            if (personal != null) {
                sendPersonalTimePacket(player, personal);
            } else {
                player.connection.send(new ClientboundSetTimePacket(level.getGameTime(), ticks, true));
            }
        }
    }

    public static void setWorldWeather(ServerLevel level, WeatherType weather, int durationSeconds) {
        if (level == null || weather == null) {
            return;
        }
        int durationTicks = Math.max(20, Math.min(20 * 86400, durationSeconds * 20));
        switch (weather) {
            case CLEAR -> level.setWeatherParameters(durationTicks, 0, false, false);
            case RAIN -> level.setWeatherParameters(0, durationTicks, true, false);
            case THUNDER -> level.setWeatherParameters(0, durationTicks, true, true);
        }
    }

    public static void setPersonalTime(ServerPlayer player, PersonalTimeState state) {
        if (player == null || state == null) {
            return;
        }
        PERSONAL_TIMES.put(player.getUUID(), state);
        sendPersonalTimePacket(player, state);
    }

    public static void resetPersonalTime(ServerPlayer player) {
        if (player == null) {
            return;
        }
        PERSONAL_TIMES.remove(player.getUUID());
        ServerLevel level = player.serverLevel();
        player.connection.send(new ClientboundSetTimePacket(level.getGameTime(), level.getDayTime(), true));
    }

    public static void sendPersonalTimePacket(ServerPlayer player, PersonalTimeState state) {
        if (player == null || state == null || player.hasDisconnected()) {
            return;
        }
        ServerLevel level = player.serverLevel();
        long displayTime = computeEffectivePersonalTime(level.getDayTime(), state);
        player.connection.send(new ClientboundSetTimePacket(level.getGameTime(), displayTime, !state.fixed()));
    }

    public static void setPersonalWeather(ServerPlayer player, WeatherType weather) {
        if (player == null || weather == null) {
            return;
        }
        PERSONAL_WEATHERS.put(player.getUUID(), weather);
        sendPersonalWeatherPackets(player, weather);
    }

    public static void resetPersonalWeather(ServerPlayer player) {
        if (player == null) {
            return;
        }
        PERSONAL_WEATHERS.remove(player.getUUID());
        ServerLevel level = player.serverLevel();
        WeatherType actual = level.isThundering() ? WeatherType.THUNDER
                : (level.isRaining() ? WeatherType.RAIN : WeatherType.CLEAR);
        sendPersonalWeatherPackets(player, actual);
    }

    public static void sendPersonalWeatherPackets(ServerPlayer player, WeatherType weather) {
        if (player == null || weather == null || player.hasDisconnected()) {
            return;
        }
        switch (weather) {
            case CLEAR -> {
                player.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.STOP_RAINING, 0.0f));
                player.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.RAIN_LEVEL_CHANGE, 0.0f));
                player.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.THUNDER_LEVEL_CHANGE, 0.0f));
            }
            case RAIN -> {
                player.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.START_RAINING, 0.0f));
                player.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.RAIN_LEVEL_CHANGE, 1.0f));
                player.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.THUNDER_LEVEL_CHANGE, 0.0f));
            }
            case THUNDER -> {
                player.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.START_RAINING, 0.0f));
                player.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.RAIN_LEVEL_CHANGE, 1.0f));
                player.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.THUNDER_LEVEL_CHANGE, 1.0f));
            }
        }
    }

    public static void reapplyForPlayer(ServerPlayer player) {
        if (player == null) {
            return;
        }
        PersonalTimeState time = PERSONAL_TIMES.get(player.getUUID());
        if (time != null) {
            sendPersonalTimePacket(player, time);
        }
        WeatherType weather = PERSONAL_WEATHERS.get(player.getUUID());
        if (weather != null) {
            sendPersonalWeatherPackets(player, weather);
        }
    }

    public static void sweepPersonalTime(MinecraftServer server) {
        if (server == null || PERSONAL_TIMES.isEmpty()) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            PersonalTimeState time = PERSONAL_TIMES.get(player.getUUID());
            if (time != null) {
                sendPersonalTimePacket(player, time);
            }
        }
    }

    public static int getActiveOverrideCount() {
        return PERSONAL_TIMES.size() + PERSONAL_WEATHERS.size();
    }

    public static void unloadPlayer(UUID uuid) {
        if (uuid != null) {
            PERSONAL_TIMES.remove(uuid);
            PERSONAL_WEATHERS.remove(uuid);
        }
    }

    public static void clearAll() {
        PERSONAL_TIMES.clear();
        PERSONAL_WEATHERS.clear();
    }
}
