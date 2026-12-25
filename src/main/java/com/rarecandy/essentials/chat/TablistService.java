package com.rarecandy.essentials.chat;

import com.mojang.logging.LogUtils;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.service.AfkService;
import com.rarecandy.essentials.service.NicknameService;
import com.rarecandy.rarecandyapi.permission.PermissionHelper;
import com.rarecandy.rarecandyapi.util.ColorUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;
import org.slf4j.Logger;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Predicate;

public final class TablistService {

    private static final Logger LOGGER = LogUtils.getLogger();

    private static volatile boolean tablistActive = false;
    private static volatile String conflictingModId = "";
    private static volatile String lastLoggedConflict = "";

    private TablistService() {
    }

    public static Optional<String> findConflictingMod(List<String> autoDisableIds, Predicate<String> isModLoaded) {
        if (autoDisableIds == null || autoDisableIds.isEmpty() || isModLoaded == null) {
            return Optional.empty();
        }
        for (String rawId : autoDisableIds) {
            if (rawId == null || rawId.isBlank()) {
                continue;
            }
            String id = rawId.trim().toLowerCase(Locale.ROOT);
            if (isModLoaded.test(id)) {
                return Optional.of(id);
            }
        }
        return Optional.empty();
    }

    public static String formatTablistText(
            String template,
            String prefix,
            String suffix,
            String group,
            String player,
            String displayName,
            boolean isAfk,
            String afkTag
    ) {
        String tpl = (template == null || template.isBlank())
                ? "{rank}&r&f{displayname}{afk_tag}"
                : template;
        String safeAfk = (isAfk && afkTag != null) ? afkTag : "";
        return RankPlaceholderResolver.formatTemplate(tpl, prefix, suffix, group, player, displayName, "")
                .replace("{afk_tag}", safeAfk);
    }

    public static void evaluateState(EssentialsConfig.ConfigSnapshot config) {
        if (config == null || !config.enableTablistFormatting()) {
            tablistActive = false;
            conflictingModId = "";
            return;
        }
        Optional<String> conflict = findConflictingMod(config.tablistAutoDisableModIds(), TablistService::isModLoadedSafe);
        if (conflict.isPresent()) {
            tablistActive = false;
            conflictingModId = conflict.get();
            if (!conflictingModId.equals(lastLoggedConflict)) {
                lastLoggedConflict = conflictingModId;
                LOGGER.info("[RareCandyEssentials] Detected conflicting tablist mod '{}'; built-in Tablist formatter disabled automatically.",
                        conflictingModId);
            }
            return;
        }
        tablistActive = true;
        conflictingModId = "";
        lastLoggedConflict = "";
    }

    public static boolean isActive() {
        return tablistActive;
    }

    public static String getConflictingModId() {
        return conflictingModId;
    }

    public static String getStatusSummary() {
        if (tablistActive) {
            return "active";
        }
        if (!conflictingModId.isEmpty()) {
            return "auto-disabled (mod '" + conflictingModId + "' detected)";
        }
        return "disabled (config)";
    }

    public static Component buildTablistComponent(ServerPlayer player) {
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        String realName = player.getGameProfile().getName();
        String displayName = NicknameService.getFormattedDisplayName(player.getUUID(), realName);
        String prefix = PermissionHelper.getPrefix(player);
        String suffix = PermissionHelper.getSuffix(player);
        String group = PermissionHelper.getPrimaryGroup(player).orElse("");
        boolean isAfk = AfkService.isAfk(player.getUUID());
        String formatted = formatTablistText(
                config.tablistFormat(),
                prefix,
                suffix,
                group,
                realName,
                displayName,
                isAfk,
                config.tablistAfkTag()
        );
        return ColorUtils.format(formatted, player);
    }

    public static void refreshPlayer(ServerPlayer player) {
        if (player == null || player.hasDisconnected()) {
            return;
        }
        player.refreshTabListName();
    }

    public static void refreshAll(MinecraftServer server) {
        if (server == null) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            refreshPlayer(player);
        }
    }

    public static void resetForTest() {
        tablistActive = false;
        conflictingModId = "";
        lastLoggedConflict = "";
    }

    private static boolean isModLoadedSafe(String modId) {
        try {
            ModList modList = ModList.get();
            return modList != null && modList.isLoaded(modId);
        } catch (Throwable ex) {
            LOGGER.debug("[RareCandyEssentials] ModList lookup failed for '{}': {}", modId, ex.getMessage());
            return false;
        }
    }
}
