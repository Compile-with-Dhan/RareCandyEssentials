package com.rarecandy.essentials.service;

import com.mojang.logging.LogUtils;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.storage.EssentialsDatabase;
import com.rarecandy.essentials.storage.StoredLocation;
import com.rarecandy.rarecandyapi.bridge.OptionalMods;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import com.rarecandy.rarecandyapi.database.DatabaseManager;
import com.rarecandy.rarecandyapi.pokemon.PokemonHelper;
import com.rarecandy.rarecandyapi.scheduler.Scheduler;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.slf4j.Logger;

import java.lang.reflect.Method;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

public final class JailService {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Pattern VALID_NAME = Pattern.compile("^[a-zA-Z0-9_-]{1,32}$");
    private static final ConcurrentHashMap<String, StoredLocation> JAILS = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<UUID, ActiveJail> ACTIVE_JAILS = new ConcurrentHashMap<>();

    public record ActiveJail(UUID uuid, String jailName, long expiresAtMs, StoredLocation returnLocation, String reason) {
        public boolean isExpired(long nowMs) {
            return expiresAtMs > 0L && nowMs >= expiresAtMs;
        }
    }

    public record DecodedExtra(String jailName, StoredLocation returnLocation) {
    }

    private JailService() {
    }

    public static boolean isValidName(String name) {
        return name != null && VALID_NAME.matcher(name.trim()).matches();
    }

    public static String normalizeName(String name) {
        return name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
    }

    public static boolean isCommandAllowedInJail(String rawCommand, List<String> allowedCommands) {
        if (allowedCommands == null || allowedCommands.isEmpty()) {
            return false;
        }
        String normalized = PunishmentService.normalizeCommandName(rawCommand);
        return !normalized.isEmpty() && allowedCommands.contains(normalized);
    }

    public static boolean hasEscapedJail(StoredLocation jailLoc, StoredLocation playerLoc, double maxRadius) {
        if (jailLoc == null || playerLoc == null || !jailLoc.isValid() || !playerLoc.isValid()) {
            return false;
        }
        if (!jailLoc.worldId().equals(playerLoc.worldId())) {
            return true;
        }
        double dx = playerLoc.x() - jailLoc.x();
        double dy = playerLoc.y() - jailLoc.y();
        double dz = playerLoc.z() - jailLoc.z();
        double distSq = (dx * dx) + (dy * dy) + (dz * dz);
        return distSq > (maxRadius * maxRadius);
    }

    public static String encodeExtraData(String jailName, StoredLocation returnLocation) {
        String locPart = (returnLocation != null && returnLocation.isValid()) ? returnLocation.serializeCompact() : "";
        return normalizeName(jailName) + "|" + locPart;
    }

    public static DecodedExtra decodeExtraData(String extraData) {
        if (extraData == null || extraData.isBlank()) {
            return new DecodedExtra("", null);
        }
        int bar = extraData.indexOf('|');
        if (bar < 0) {
            return new DecodedExtra(normalizeName(extraData), null);
        }
        String jail = normalizeName(extraData.substring(0, bar));
        StoredLocation loc = StoredLocation.parseCompact(extraData.substring(bar + 1));
        return new DecodedExtra(jail, loc);
    }

    public static int reloadFromDatabase() {
        Map<String, StoredLocation> loaded = EssentialsDatabase.loadAllJailsSync();
        JAILS.clear();
        JAILS.putAll(loaded);
        return JAILS.size();
    }

    public static boolean setJail(String name, StoredLocation location, String createdBy) {
        if (!isValidName(name) || location == null || !location.isValid()) {
            return false;
        }
        String normalized = normalizeName(name);
        JAILS.put(normalized, location);
        EssentialsDatabase.saveJailAsync(normalized, location, createdBy, System.currentTimeMillis());
        return true;
    }

    public static boolean deleteJail(String name) {
        String normalized = normalizeName(name);
        if (JAILS.remove(normalized) == null) {
            return false;
        }
        EssentialsDatabase.deleteJailAsync(normalized);
        return true;
    }

    public static Optional<StoredLocation> getJail(String name) {
        return name == null ? Optional.empty() : Optional.ofNullable(JAILS.get(normalizeName(name)));
    }

    public static Map<String, StoredLocation> snapshotJails() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(JAILS));
    }

    public static boolean isJailed(UUID uuid) {
        return uuid != null && ACTIVE_JAILS.containsKey(uuid);
    }

    public static Optional<ActiveJail> getActiveJail(UUID uuid) {
        return uuid == null ? Optional.empty() : Optional.ofNullable(ACTIVE_JAILS.get(uuid));
    }

    public static void jailPlayer(
            MinecraftServer server,
            UUID targetUuid,
            String targetName,
            String jailName,
            UUID actorUuid,
            String actorName,
            String reason,
            long expiresAtMs
    ) {
        long now = System.currentTimeMillis();
        String normalizedJail = normalizeName(jailName);
        StoredLocation jailLoc = JAILS.get(normalizedJail);
        ServerPlayer online = server != null ? server.getPlayerList().getPlayer(targetUuid) : null;
        StoredLocation returnLoc = online != null ? TeleportService.captureLocation(online) : null;
        String safeReason = (reason == null || reason.isBlank()) ? EssentialsConfig.get().defaultJailReason() : reason.trim();
        String extra = encodeExtraData(normalizedJail, returnLoc);

        EssentialsDatabase.revokeActivePunishmentsByUuidSync(targetUuid, actorName, now, "JAIL");
        EssentialsDatabase.insertPunishmentSync(
                "JAIL", targetUuid, targetName, null, actorUuid, actorName, safeReason, now, expiresAtMs, true, extra
        );
        ACTIVE_JAILS.put(targetUuid, new ActiveJail(targetUuid, normalizedJail, expiresAtMs, returnLoc, safeReason));

        if (online != null && jailLoc != null) {
            endPixelmonBattleIfActive(online);
            TeleportService.executeTeleportNow(online, jailLoc, true, false, null);
        }
        PunishmentService.sendWebhookAudit("JAIL", targetName + " [" + normalizedJail + "]", actorName, safeReason, expiresAtMs, now, 0xFF8800);
    }

    public static void unjailPlayer(MinecraftServer server, UUID targetUuid, String targetName, String actorName) {
        long now = System.currentTimeMillis();
        ActiveJail active = ACTIVE_JAILS.remove(targetUuid);
        EssentialsDatabase.revokeActivePunishmentsByUuidSync(targetUuid, actorName, now, "JAIL");
        if (server != null) {
            ServerPlayer online = server.getPlayerList().getPlayer(targetUuid);
            if (online != null) {
                if (active != null && active.returnLocation() != null && active.returnLocation().isValid()) {
                    TeleportService.executeTeleportNow(online, active.returnLocation(), true, true, null);
                }
                LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
                CommandHelper.sendSuccess(online.createCommandSourceStack(),
                        LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.jailReleased(), Map.of("target", targetName))));
            }
        }
        PunishmentService.sendWebhookAudit("UNJAIL", targetName, actorName, "Released from jail", 0L, now, 0x55FF55);
    }

    public static void loadJailOnJoin(ServerPlayer player, long nowMs) {
        if (player == null || !DatabaseManager.isAvailable()) {
            return;
        }
        UUID uuid = player.getUUID();
        DatabaseManager.runAsyncDbTask(() -> {
            Optional<EssentialsDatabase.PunishmentRecord> opt = EssentialsDatabase.findActiveByTypeForUuidSync(uuid, "JAIL");
            if (opt.isEmpty()) {
                ACTIVE_JAILS.remove(uuid);
                return;
            }
            EssentialsDatabase.PunishmentRecord rec = opt.get();
            if (rec.expiresAtMs() > 0L && nowMs >= rec.expiresAtMs()) {
                EssentialsDatabase.deactivatePunishmentByIdSync(rec.id(), "expired", nowMs);
                ACTIVE_JAILS.remove(uuid);
                return;
            }
            DecodedExtra extra = decodeExtraData(rec.extraData());
            ActiveJail active = new ActiveJail(uuid, extra.jailName(), rec.expiresAtMs(), extra.returnLocation(), rec.reason());
            ACTIVE_JAILS.put(uuid, active);
            StoredLocation jailLoc = JAILS.get(extra.jailName());
            if (jailLoc != null) {
                Scheduler.sync(() -> {
                    if (!player.hasDisconnected()) {
                        TeleportService.executeTeleportNow(player, jailLoc, true, false, null);
                    }
                });
            }
        });
    }

    public static void sweepJailedPlayers(MinecraftServer server, long nowMs) {
        if (server == null || ACTIVE_JAILS.isEmpty()) {
            return;
        }
        double maxRadius = EssentialsConfig.get().jailMaxEscapeRadius();
        for (ActiveJail active : ACTIVE_JAILS.values()) {
            if (active.isExpired(nowMs)) {
                ServerPlayer player = server.getPlayerList().getPlayer(active.uuid());
                String name = player != null ? player.getGameProfile().getName() : active.uuid().toString();
                unjailPlayer(server, active.uuid(), name, "expired");
                continue;
            }
            ServerPlayer player = server.getPlayerList().getPlayer(active.uuid());
            if (player == null) {
                continue;
            }
            StoredLocation jailLoc = JAILS.get(active.jailName());
            if (jailLoc != null && hasEscapedJail(jailLoc, TeleportService.captureLocation(player), maxRadius)) {
                TeleportService.executeTeleportNow(player, jailLoc, true, false, null);
            }
        }
    }

    public static int getActiveJailCount() {
        return ACTIVE_JAILS.size();
    }

    public static void unloadPlayer(UUID uuid) {
        ACTIVE_JAILS.remove(uuid);
    }

    public static void endPixelmonBattleIfActive(ServerPlayer target) {
        if (target == null || !OptionalMods.isPixelmonPresent()) {
            return;
        }
        try {
            if (!PokemonHelper.isInBattle(target)) {
                return;
            }
            Class<?> registryClass = Class.forName("com.pixelmonmod.pixelmon.battles.BattleRegistry");
            Method getBattle = registryClass.getMethod("getBattle", Entity.class);
            Object controller = getBattle.invoke(null, target);
            if (controller != null) {
                Method endNoXp = controller.getClass().getMethod("endBattleWithoutXP");
                endNoXp.invoke(controller);
            }
        } catch (Throwable ex) {
            LOGGER.warn("[RareCandyEssentials] Failed to end Pixelmon battle before jailing {}: {}",
                    target.getGameProfile().getName(), ex.getMessage());
        }
    }

    public static void clearAll() {
        JAILS.clear();
        ACTIVE_JAILS.clear();
    }
}
