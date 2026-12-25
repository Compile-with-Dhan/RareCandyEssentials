package com.rarecandy.essentials.service;

import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.storage.EssentialsDatabase;
import com.rarecandy.rarecandyapi.util.ColorUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

public final class NicknameService {

    public enum ValidationStatus {
        OK,
        INVALID_LENGTH,
        INVALID_CHARS,
        BLACKLISTED,
        IMPERSONATION
    }

    private static final Pattern ALLOWED_VISIBLE_CHARS = Pattern.compile("^[A-Za-z0-9_ -]+$");
    private static final Pattern HEX_TAG_PATTERN = Pattern.compile("(?i)(&#[0-9a-f]{6}|<#[0-9a-f]{6}>|</#[0-9a-f]{6}>|<gradient:[^>]*>|</gradient>|<rainbow(:[^>]*)?>|</rainbow>)");
    private static final Pattern LEGACY_COLOR_PATTERN = Pattern.compile("(?i)[&\u00A7][0-9a-f]");
    private static final Pattern NAMED_COLOR_TAG_PATTERN = Pattern.compile("(?i)</?(black|dark_blue|dark_green|dark_aqua|dark_red|dark_purple|gold|gray|grey|dark_gray|dark_grey|blue|green|aqua|red|light_purple|yellow|white)>");
    private static final Pattern LEGACY_FORMAT_PATTERN = Pattern.compile("(?i)[&\u00A7][k-or]");
    private static final Pattern FORMAT_TAG_PATTERN = Pattern.compile("(?i)</?(bold|b|italic|i|underlined|u|strikethrough|st|obfuscated|obf|reset)>");

    private static final ConcurrentHashMap<UUID, String> NICKNAMES = new ConcurrentHashMap<>();

    private NicknameService() {
    }

    public static String stripSurroundingQuotes(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim();
        if (trimmed.length() >= 2 && trimmed.startsWith("\"") && trimmed.endsWith("\"")) {
            return trimmed.substring(1, trimmed.length() - 1).trim();
        }
        return trimmed;
    }

    public static String sanitizeFormatting(
            String raw,
            boolean allowGlobal,
            boolean allowColor,
            boolean allowRgb,
            boolean allowFormat
    ) {
        if (raw == null) {
            return "";
        }
        String result = stripSurroundingQuotes(raw);
        if (!allowGlobal) {
            return ColorUtils.stripColors(result);
        }
        if (!allowRgb) {
            result = HEX_TAG_PATTERN.matcher(result).replaceAll("");
        }
        if (!allowColor) {
            result = LEGACY_COLOR_PATTERN.matcher(result).replaceAll("");
            result = NAMED_COLOR_TAG_PATTERN.matcher(result).replaceAll("");
        }
        if (!allowFormat) {
            result = LEGACY_FORMAT_PATTERN.matcher(result).replaceAll("");
            result = FORMAT_TAG_PATTERN.matcher(result).replaceAll("");
        }
        return result;
    }

    public static String getFormattedDisplayName(String prefix, String nickname, String fallbackUsername) {
        if (nickname == null || nickname.isBlank()) {
            return fallbackUsername != null ? fallbackUsername : "Unknown";
        }
        return (prefix != null ? prefix : "") + nickname;
    }

    public static ValidationStatus validateNickname(
            String formattedNick,
            int minLength,
            int maxLength,
            List<String> blacklist,
            String ownRealName,
            Set<String> otherRealNames,
            boolean allowImpersonation
    ) {
        String plain = ColorUtils.stripColors(stripSurroundingQuotes(formattedNick)).trim();
        if (plain.isEmpty() || plain.length() < minLength || plain.length() > maxLength) {
            return ValidationStatus.INVALID_LENGTH;
        }
        if (!ALLOWED_VISIBLE_CHARS.matcher(plain).matches()) {
            return ValidationStatus.INVALID_CHARS;
        }
        String lowerPlain = plain.toLowerCase(Locale.ROOT);
        if (blacklist != null) {
            for (String blocked : blacklist) {
                if (blocked != null && !blocked.isBlank() && lowerPlain.contains(blocked.trim().toLowerCase(Locale.ROOT))) {
                    return ValidationStatus.BLACKLISTED;
                }
            }
        }
        if (!allowImpersonation && otherRealNames != null) {
            String ownLower = ownRealName != null ? ownRealName.toLowerCase(Locale.ROOT) : "";
            for (String other : otherRealNames) {
                if (other == null || other.isBlank()) {
                    continue;
                }
                String otherLower = other.toLowerCase(Locale.ROOT);
                if (!otherLower.equals(ownLower) && lowerPlain.equals(otherLower)) {
                    return ValidationStatus.IMPERSONATION;
                }
            }
        }
        return ValidationStatus.OK;
    }

    public static boolean matchesRealname(String query, String realName, String nickname) {
        if (query == null || query.isBlank()) {
            return false;
        }
        String q = ColorUtils.stripColors(query).trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) {
            return false;
        }
        if (realName != null && realName.toLowerCase(Locale.ROOT).contains(q)) {
            return true;
        }
        if (nickname != null) {
            String plainNick = ColorUtils.stripColors(nickname).toLowerCase(Locale.ROOT);
            return plainNick.contains(q);
        }
        return false;
    }

    public static void applyLoadedProfile(EssentialsDatabase.SocialProfile profile) {
        if (profile == null || profile.uuid() == null) {
            return;
        }
        if (profile.nickname() != null && !profile.nickname().isBlank()) {
            NICKNAMES.put(profile.uuid(), profile.nickname());
        } else {
            NICKNAMES.remove(profile.uuid());
        }
    }

    public static Optional<String> getNickname(UUID uuid) {
        return uuid == null ? Optional.empty() : Optional.ofNullable(NICKNAMES.get(uuid));
    }

    public static String getFormattedDisplayName(UUID uuid, String fallbackUsername) {
        Optional<String> nick = getNickname(uuid);
        return getFormattedDisplayName(EssentialsConfig.get().nicknamePrefix(), nick.orElse(null), fallbackUsername);
    }

    public static Component buildDisplayComponent(UUID uuid, String fallbackUsername) {
        return ColorUtils.format(getFormattedDisplayName(uuid, fallbackUsername));
    }

    public static void setNickname(ServerPlayer target, String sanitizedNick) {
        if (target == null) {
            return;
        }
        if (sanitizedNick == null || sanitizedNick.isBlank()) {
            NICKNAMES.remove(target.getUUID());
        } else {
            NICKNAMES.put(target.getUUID(), sanitizedNick);
        }
        MessagingService.persistSocialProfile(target.getUUID());
        target.refreshDisplayName();
        target.refreshTabListName();
    }

    public static String sanitizeForPlayer(ServerPlayer actor, String rawNick) {
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        boolean allowColor = actor != null && EssentialsPermissions.hasBypass(actor, EssentialsPermissions.NICK_COLOR);
        boolean allowRgb = actor != null && (EssentialsPermissions.hasBypass(actor, EssentialsPermissions.NICK_HEX)
                || EssentialsPermissions.hasBypass(actor, EssentialsPermissions.NICK_RGB));
        boolean allowFormat = actor != null && EssentialsPermissions.hasBypass(actor, EssentialsPermissions.NICK_FORMAT);
        return sanitizeFormatting(rawNick, config.nicknameAllowFormatting(), allowColor, allowRgb, allowFormat);
    }

    public static Map<UUID, String> snapshotAll() {
        return Map.copyOf(NICKNAMES);
    }

    public static void unloadPlayer(UUID uuid) {
        if (uuid != null) {
            NICKNAMES.remove(uuid);
        }
    }

    public static void clearAll() {
        NICKNAMES.clear();
    }
}
