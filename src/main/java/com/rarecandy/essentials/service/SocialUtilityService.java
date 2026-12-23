package com.rarecandy.essentials.service;

import com.mojang.logging.LogUtils;
import com.rarecandy.essentials.storage.EssentialsDatabase;
import com.rarecandy.essentials.storage.StoredLocation;
import com.rarecandy.essentials.storage.UserData;
import com.rarecandy.essentials.storage.UserRepository;
import com.rarecandy.rarecandyapi.economy.EconomyHelper;
import com.rarecandy.rarecandyapi.permission.PermissionHelper;
import com.rarecandy.rarecandyapi.util.TimeUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;

import java.math.BigDecimal;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class SocialUtilityService {

    private static final Logger LOGGER = LogUtils.getLogger();

    public record NearbyEntry(String name, double distance) {
    }

    private SocialUtilityService() {
    }

    public static Map<String, List<String>> groupVisiblePlayers(MinecraftServer server, boolean includeVanished) {
        Map<String, List<String>> groups = new LinkedHashMap<>();
        if (server == null) {
            return groups;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!includeVanished && AfkService.isVanished(player.getUUID())) {
                continue;
            }
            String group = PermissionHelper.getPrimaryGroup(player).orElse("default");
            String label = player.getGameProfile().getName();
            if (AfkService.isAfk(player.getUUID())) {
                label = "[AFK] " + label;
            }
            groups.computeIfAbsent(group, k -> new ArrayList<>()).add(label);
        }
        return groups;
    }

    public static List<NearbyEntry> findNearbyPlayers(
            ServerPlayer origin,
            double radius,
            boolean includeVanished
    ) {
        List<NearbyEntry> entries = new ArrayList<>();
        if (origin == null || origin.getServer() == null) {
            return entries;
        }
        double radiusSq = radius * radius;
        String originWorld = origin.serverLevel().dimension().location().toString();
        for (ServerPlayer candidate : origin.getServer().getPlayerList().getPlayers()) {
            if (candidate.getUUID().equals(origin.getUUID())) {
                continue;
            }
            if (!includeVanished && AfkService.isVanished(candidate.getUUID())) {
                continue;
            }
            if (!originWorld.equals(candidate.serverLevel().dimension().location().toString())) {
                continue;
            }
            double distSq = candidate.distanceToSqr(origin);
            if (distSq <= radiusSq) {
                entries.add(new NearbyEntry(candidate.getGameProfile().getName(), Math.sqrt(distSq)));
            }
        }
        entries.sort(Comparator.comparingDouble(NearbyEntry::distance));
        return entries;
    }

    public static List<String> buildWhoisLines(ServerPlayer target, long nowMs) {
        List<String> lines = new ArrayList<>();
        UUID uuid = target.getUUID();
        String realName = target.getGameProfile().getName();
        String nick = NicknameService.getNickname(uuid).orElse(realName);
        String world = target.serverLevel().dimension().location().toString();
        StoredLocation loc = TeleportService.captureLocation(target);
        long playtimeMs = UserRepository.getCached(uuid).map(u -> u.computeTotalPlaytimeMs(nowMs)).orElse(0L);

        lines.add("<#33CCFF>--- Whois: &f" + realName + " <#33CCFF>---");
        lines.add("&7Nickname: &f" + nick);
        lines.add("&7UUID: &f" + uuid);
        lines.add("&7Health/Food: &f" + Math.round(target.getHealth()) + "/" + Math.round(target.getMaxHealth())
                + " &7| Food: &f" + target.getFoodData().getFoodLevel() + "/20");
        lines.add("&7Gamemode: &f" + target.gameMode.getGameModeForPlayer().getName());
        lines.add("&7Location: &f" + world + " (" + loc.formatX() + ", " + loc.formatY() + ", " + loc.formatZ() + ")");
        lines.add("&7Fly/OP: &fmayFly=" + target.mayFly() + ", flying=" + target.getAbilities().flying
                + ", op=" + target.hasPermissions(2));
        lines.add("&7AFK: &f" + (AfkService.isAfk(uuid) ? "yes" : "no"));
        lines.add("&7Playtime: &f" + TimeUtil.formatDuration(playtimeMs));
        try {
            BigDecimal balance = EconomyHelper.getBalanceDecimal(target);
            lines.add("&7Balance: &f" + EconomyHelper.format(balance));
        } catch (Throwable ex) {
            LOGGER.warn("[RareCandyEssentials] Failed to read balance for {}: {}", realName, ex.getMessage());
            lines.add("&7Balance: &funavailable");
        }
        return lines;
    }

    public static Optional<String> buildSeenOfflineDetail(UUID targetUuid, boolean includeExtra, long nowMs) {
        EssentialsDatabase.UserLoadResult loaded = EssentialsDatabase.loadUserSync(targetUuid);
        if (loaded.status() != EssentialsDatabase.LoadStatus.FOUND || loaded.userData() == null) {
            return Optional.empty();
        }
        UserData data = loaded.userData();
        long refTime = data.getLastQuitMs() > 0L ? data.getLastQuitMs() : data.getLastJoinMs();
        long elapsed = Math.max(0L, nowMs - refTime);
        StringBuilder sb = new StringBuilder();
        sb.append(TimeUtil.formatDuration(elapsed));
        if (includeExtra && data.getLogoutLocation() != null && data.getLogoutLocation().isValid()) {
            StoredLocation loc = data.getLogoutLocation();
            sb.append(" &7@ &f").append(loc.worldId())
                    .append(" (").append(loc.formatX()).append(", ").append(loc.formatY()).append(", ").append(loc.formatZ()).append(")");
        }
        return Optional.of(sb.toString());
    }
}
