package com.rarecandy.essentials.util;

import com.rarecandy.essentials.storage.EssentialsDatabase;
import com.rarecandy.essentials.storage.UserRepository;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public final class PlayerLookupService {

    public static final int MAX_AMBIGUOUS_MATCHES = 5;

    public enum Status {
        EXACT_ONLINE,
        FUZZY_ONLINE,
        EXACT_OFFLINE,
        FUZZY_OFFLINE,
        AMBIGUOUS,
        NEVER_JOINED
    }

    public record PlayerEntry(UUID uuid, String name) {
    }

    public record LookupResult(
            Status status,
            UUID uuid,
            String name,
            List<String> ambiguousMatches
    ) {
        public boolean isFound() {
            return status == Status.EXACT_ONLINE
                    || status == Status.FUZZY_ONLINE
                    || status == Status.EXACT_OFFLINE
                    || status == Status.FUZZY_OFFLINE;
        }

        public boolean isOnline() {
            return status == Status.EXACT_ONLINE || status == Status.FUZZY_ONLINE;
        }

        public boolean isOffline() {
            return status == Status.EXACT_OFFLINE || status == Status.FUZZY_OFFLINE;
        }

        public boolean isAmbiguous() {
            return status == Status.AMBIGUOUS;
        }

        public boolean isNeverJoined() {
            return status == Status.NEVER_JOINED;
        }
    }

    private PlayerLookupService() {
    }

    public static LookupResult resolve(
            String rawQuery,
            Collection<PlayerEntry> onlinePlayers,
            Collection<PlayerEntry> knownOfflinePlayers
    ) {
        if (rawQuery == null || rawQuery.isBlank()) {
            return new LookupResult(Status.NEVER_JOINED, null, "", List.of());
        }
        String query = rawQuery.trim();
        String lower = query.toLowerCase(Locale.ROOT);

        List<PlayerEntry> online = dedupe(onlinePlayers);
        List<PlayerEntry> offline = dedupeExcluding(knownOfflinePlayers, online);

        for (PlayerEntry entry : online) {
            if (entry.name().equalsIgnoreCase(query)) {
                return new LookupResult(Status.EXACT_ONLINE, entry.uuid(), entry.name(), List.of());
            }
        }

        List<PlayerEntry> onlinePrefix = filterPrefix(online, lower);
        if (onlinePrefix.size() == 1) {
            PlayerEntry only = onlinePrefix.get(0);
            return new LookupResult(Status.FUZZY_ONLINE, only.uuid(), only.name(), List.of());
        }
        if (onlinePrefix.size() > 1) {
            return ambiguous(onlinePrefix);
        }

        for (PlayerEntry entry : offline) {
            if (entry.name().equalsIgnoreCase(query)) {
                return new LookupResult(Status.EXACT_OFFLINE, entry.uuid(), entry.name(), List.of());
            }
        }

        List<PlayerEntry> offlinePrefix = filterPrefix(offline, lower);
        if (offlinePrefix.size() == 1) {
            PlayerEntry only = offlinePrefix.get(0);
            return new LookupResult(Status.FUZZY_OFFLINE, only.uuid(), only.name(), List.of());
        }
        if (offlinePrefix.size() > 1) {
            return ambiguous(offlinePrefix);
        }

        List<PlayerEntry> onlineContains = filterContains(online, lower);
        if (onlineContains.size() == 1) {
            PlayerEntry only = onlineContains.get(0);
            return new LookupResult(Status.FUZZY_ONLINE, only.uuid(), only.name(), List.of());
        }
        if (onlineContains.size() > 1) {
            return ambiguous(onlineContains);
        }

        List<PlayerEntry> offlineContains = filterContains(offline, lower);
        if (offlineContains.size() == 1) {
            PlayerEntry only = offlineContains.get(0);
            return new LookupResult(Status.FUZZY_OFFLINE, only.uuid(), only.name(), List.of());
        }
        if (offlineContains.size() > 1) {
            return ambiguous(offlineContains);
        }

        return new LookupResult(Status.NEVER_JOINED, null, query, List.of());
    }

    public static LookupResult resolve(MinecraftServer server, String rawQuery) {
        if (server == null || rawQuery == null || rawQuery.isBlank()) {
            return new LookupResult(Status.NEVER_JOINED, null, rawQuery != null ? rawQuery.trim() : "", List.of());
        }
        List<PlayerEntry> online = collectOnline(server);
        List<PlayerEntry> known = collectKnownFromDatabase();
        return resolve(rawQuery, online, known);
    }

    public static LookupResult resolveOnlineOnly(MinecraftServer server, String rawQuery) {
        if (server == null || rawQuery == null || rawQuery.isBlank()) {
            return new LookupResult(Status.NEVER_JOINED, null, rawQuery != null ? rawQuery.trim() : "", List.of());
        }
        return resolve(rawQuery, collectOnline(server), collectKnownFromDatabase());
    }

    public static List<PlayerEntry> collectOnline(MinecraftServer server) {
        List<PlayerEntry> out = new ArrayList<>();
        if (server == null) {
            return out;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            out.add(new PlayerEntry(player.getUUID(), player.getGameProfile().getName()));
        }
        return out;
    }

    public static List<PlayerEntry> collectKnownFromDatabase() {
        List<PlayerEntry> out = new ArrayList<>();
        for (EssentialsDatabase.KnownUserEntry entry : EssentialsDatabase.findAllKnownUsers()) {
            if (entry.uuid() != null && entry.username() != null && !entry.username().isBlank()) {
                out.add(new PlayerEntry(entry.uuid(), entry.username()));
            }
        }
        if (out.isEmpty()) {
            for (UUID uuid : UserRepository.getCachedUuids()) {
                UserRepository.getCached(uuid).ifPresent(user -> out.add(new PlayerEntry(uuid, user.getUsername())));
            }
        }
        return out;
    }

    public static String formatMatches(List<String> matches) {
        if (matches == null || matches.isEmpty()) {
            return "";
        }
        return String.join(", ", matches);
    }

    private static LookupResult ambiguous(List<PlayerEntry> entries) {
        List<String> names = new ArrayList<>();
        int limit = Math.min(MAX_AMBIGUOUS_MATCHES, entries.size());
        for (int i = 0; i < limit; i++) {
            names.add(entries.get(i).name());
        }
        return new LookupResult(Status.AMBIGUOUS, null, "", List.copyOf(names));
    }

    private static List<PlayerEntry> dedupe(Collection<PlayerEntry> input) {
        Map<UUID, PlayerEntry> map = new LinkedHashMap<>();
        if (input != null) {
            for (PlayerEntry entry : input) {
                if (entry != null && entry.uuid() != null && entry.name() != null && !entry.name().isBlank()) {
                    map.putIfAbsent(entry.uuid(), entry);
                }
            }
        }
        return new ArrayList<>(map.values());
    }

    private static List<PlayerEntry> dedupeExcluding(Collection<PlayerEntry> input, List<PlayerEntry> excluded) {
        Map<UUID, PlayerEntry> excludedIds = new LinkedHashMap<>();
        for (PlayerEntry entry : excluded) {
            excludedIds.put(entry.uuid(), entry);
        }
        Map<UUID, PlayerEntry> map = new LinkedHashMap<>();
        if (input != null) {
            for (PlayerEntry entry : input) {
                if (entry != null && entry.uuid() != null && entry.name() != null && !entry.name().isBlank()
                        && !excludedIds.containsKey(entry.uuid())) {
                    map.putIfAbsent(entry.uuid(), entry);
                }
            }
        }
        return new ArrayList<>(map.values());
    }

    private static List<PlayerEntry> filterPrefix(List<PlayerEntry> list, String lowerQuery) {
        List<PlayerEntry> out = new ArrayList<>();
        for (PlayerEntry entry : list) {
            if (entry.name().toLowerCase(Locale.ROOT).startsWith(lowerQuery)) {
                out.add(entry);
            }
        }
        return out;
    }

    private static List<PlayerEntry> filterContains(List<PlayerEntry> list, String lowerQuery) {
        List<PlayerEntry> out = new ArrayList<>();
        for (PlayerEntry entry : list) {
            if (entry.name().toLowerCase(Locale.ROOT).contains(lowerQuery)) {
                out.add(entry);
            }
        }
        return out;
    }
}
