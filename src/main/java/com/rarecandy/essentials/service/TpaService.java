package com.rarecandy.essentials.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class TpaService {

    public enum RequestType {
        TPA,
        TPA_HERE
    }

    public enum SendStatus {
        SENT,
        AUTO_ACCEPTED,
        SELF_REQUEST,
        TARGET_TOGGLED
    }

    public record TpaRequest(
            UUID senderId,
            String senderName,
            UUID targetId,
            String targetName,
            RequestType type,
            long createdAtMs,
            long expiresAtMs
    ) {
        public boolean isExpired(long nowMs) {
            return nowMs >= expiresAtMs;
        }
    }

    public record SendResult(SendStatus status, TpaRequest request) {
    }

    private static final ConcurrentHashMap<UUID, ConcurrentHashMap<UUID, TpaRequest>> INCOMING = new ConcurrentHashMap<>();
    private static final Set<UUID> TP_TOGGLED = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> TP_AUTO = ConcurrentHashMap.newKeySet();

    private TpaService() {
    }

    public static boolean toggleRequests(UUID playerId) {
        if (playerId == null) {
            return false;
        }
        if (TP_TOGGLED.remove(playerId)) {
            return false;
        }
        TP_TOGGLED.add(playerId);
        return true;
    }

    public static boolean isToggled(UUID playerId) {
        return playerId != null && TP_TOGGLED.contains(playerId);
    }

    public static boolean toggleAutoAccept(UUID playerId) {
        if (playerId == null) {
            return false;
        }
        if (TP_AUTO.remove(playerId)) {
            return false;
        }
        TP_AUTO.add(playerId);
        return true;
    }

    public static boolean isAutoAccept(UUID playerId) {
        return playerId != null && TP_AUTO.contains(playerId);
    }

    public static SendResult sendRequest(
            UUID senderId,
            String senderName,
            UUID targetId,
            String targetName,
            RequestType type,
            int expireSeconds,
            long nowMs
    ) {
        if (senderId == null || targetId == null || type == null) {
            return new SendResult(SendStatus.SELF_REQUEST, null);
        }
        if (senderId.equals(targetId)) {
            return new SendResult(SendStatus.SELF_REQUEST, null);
        }
        if (isToggled(targetId)) {
            return new SendResult(SendStatus.TARGET_TOGGLED, null);
        }
        pruneExpired(nowMs);
        long safeExpireMs = Math.max(1L, expireSeconds) * 1000L;
        TpaRequest request = new TpaRequest(
                senderId,
                senderName != null ? senderName : "Unknown",
                targetId,
                targetName != null ? targetName : "Unknown",
                type,
                nowMs,
                nowMs + safeExpireMs
        );
        if (isAutoAccept(targetId)) {
            return new SendResult(SendStatus.AUTO_ACCEPTED, request);
        }
        INCOMING.computeIfAbsent(targetId, k -> new ConcurrentHashMap<>()).put(senderId, request);
        return new SendResult(SendStatus.SENT, request);
    }

    public static Optional<TpaRequest> consumeRequest(UUID targetId, UUID optionalSenderId, long nowMs) {
        if (targetId == null) {
            return Optional.empty();
        }
        pruneExpired(nowMs);
        ConcurrentHashMap<UUID, TpaRequest> bucket = INCOMING.get(targetId);
        if (bucket == null || bucket.isEmpty()) {
            return Optional.empty();
        }
        if (optionalSenderId != null) {
            return Optional.ofNullable(bucket.remove(optionalSenderId));
        }
        Optional<TpaRequest> latest = bucket.values().stream()
                .max(Comparator.comparingLong(TpaRequest::createdAtMs));
        if (latest.isEmpty()) {
            return Optional.empty();
        }
        TpaRequest req = latest.get();
        bucket.remove(req.senderId(), req);
        return Optional.of(req);
    }

    public static Optional<TpaRequest> cancelOutgoing(UUID senderId, UUID optionalTargetId, long nowMs) {
        if (senderId == null) {
            return Optional.empty();
        }
        pruneExpired(nowMs);
        if (optionalTargetId != null) {
            ConcurrentHashMap<UUID, TpaRequest> bucket = INCOMING.get(optionalTargetId);
            if (bucket == null) {
                return Optional.empty();
            }
            return Optional.ofNullable(bucket.remove(senderId));
        }
        TpaRequest newest = null;
        for (Map.Entry<UUID, ConcurrentHashMap<UUID, TpaRequest>> entry : INCOMING.entrySet()) {
            TpaRequest candidate = entry.getValue().get(senderId);
            if (candidate != null && (newest == null || candidate.createdAtMs() > newest.createdAtMs())) {
                newest = candidate;
            }
        }
        if (newest != null) {
            ConcurrentHashMap<UUID, TpaRequest> bucket = INCOMING.get(newest.targetId());
            if (bucket != null) {
                bucket.remove(senderId, newest);
            }
            return Optional.of(newest);
        }
        return Optional.empty();
    }

    public static List<TpaRequest> getPendingForTarget(UUID targetId, long nowMs) {
        pruneExpired(nowMs);
        ConcurrentHashMap<UUID, TpaRequest> bucket = INCOMING.get(targetId);
        if (bucket == null || bucket.isEmpty()) {
            return List.of();
        }
        List<TpaRequest> list = new ArrayList<>(bucket.values());
        list.sort(Comparator.comparingLong(TpaRequest::createdAtMs).reversed());
        return list;
    }

    public static void pruneExpired(long nowMs) {
        Iterator<Map.Entry<UUID, ConcurrentHashMap<UUID, TpaRequest>>> mapIter = INCOMING.entrySet().iterator();
        while (mapIter.hasNext()) {
            ConcurrentHashMap<UUID, TpaRequest> bucket = mapIter.next().getValue();
            bucket.values().removeIf(req -> req.isExpired(nowMs));
            if (bucket.isEmpty()) {
                mapIter.remove();
            }
        }
    }

    public static void cleanupPlayer(UUID playerId) {
        if (playerId == null) {
            return;
        }
        INCOMING.remove(playerId);
        for (ConcurrentHashMap<UUID, TpaRequest> bucket : INCOMING.values()) {
            bucket.remove(playerId);
        }
        TP_TOGGLED.remove(playerId);
        TP_AUTO.remove(playerId);
    }

    public static void clearAll() {
        INCOMING.clear();
        TP_TOGGLED.clear();
        TP_AUTO.clear();
    }
}
