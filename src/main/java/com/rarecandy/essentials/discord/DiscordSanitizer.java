package com.rarecandy.essentials.discord;

import com.rarecandy.rarecandyapi.util.ColorUtils;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

public final class DiscordSanitizer {

    public static final int MAX_DISCORD_MESSAGE_LENGTH = 1950;
    public static final int CLOSE_AUTH_FAILED = 4004;
    public static final int CLOSE_INVALID_SHARD = 4010;
    public static final int CLOSE_INVALID_INTENTS = 4013;
    public static final int CLOSE_DISALLOWED_INTENTS = 4014;

    private static final String LINK_CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int LINK_CODE_LENGTH = 6;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final Pattern ANSI_PATTERN = Pattern.compile("\u001B\\[[0-9;]*[A-Za-z]");
    private static final Pattern EVERYONE_PATTERN = Pattern.compile("(?i)@everyone");
    private static final Pattern HERE_PATTERN = Pattern.compile("(?i)@here");

    private DiscordSanitizer() {
    }

    public static boolean isNonRecoverableCloseCode(int closeCode) {
        return closeCode == CLOSE_AUTH_FAILED
                || closeCode == CLOSE_INVALID_SHARD
                || closeCode == CLOSE_INVALID_INTENTS
                || closeCode == CLOSE_DISALLOWED_INTENTS;
    }

    public static String describeCloseCode(int closeCode) {
        return switch (closeCode) {
            case CLOSE_AUTH_FAILED -> "4004 Authentication failed: verify botToken in discord.json.";
            case CLOSE_INVALID_SHARD -> "4010 Invalid shard configuration.";
            case CLOSE_INVALID_INTENTS -> "4013 Invalid gateway intents requested.";
            case CLOSE_DISALLOWED_INTENTS -> "4014 Disallowed intents: enable Message Content Intent in Discord Developer Portal.";
            case 1000 -> "1000 Normal closure.";
            case 1006 -> "1006 Abnormal closure.";
            default -> "Close code " + closeCode;
        };
    }

    public static String sanitizeMcToDiscord(String input, boolean sanitizeMentions) {
        if (input == null || input.isEmpty()) {
            return "";
        }
        String stripped = ColorUtils.stripColors(input);
        stripped = stripped.replace("\r\n", "\n").replace('\r', '\n');
        if (sanitizeMentions) {
            stripped = EVERYONE_PATTERN.matcher(stripped).replaceAll("@ everyone");
            stripped = HERE_PATTERN.matcher(stripped).replaceAll("@ here");
        }
        return stripped;
    }

    public static String stripAnsi(String input) {
        if (input == null || input.isEmpty()) {
            return "";
        }
        return ANSI_PATTERN.matcher(input).replaceAll("");
    }

    public static String redactSecrets(String line, String botToken, String... webhookUrls) {
        if (line == null || line.isEmpty()) {
            return "";
        }
        String out = stripAnsi(line);
        if (botToken != null && !botToken.isBlank()) {
            out = out.replace(botToken.trim(), "[REDACTED_TOKEN]");
        }
        if (webhookUrls != null) {
            for (String url : webhookUrls) {
                if (url != null && !url.isBlank()) {
                    out = out.replace(url.trim(), "[REDACTED_WEBHOOK]");
                }
            }
        }
        return out;
    }

    public static boolean matchesAnyFilterPattern(String line, List<String> patterns) {
        if (line == null || patterns == null || patterns.isEmpty()) {
            return false;
        }
        String lower = line.toLowerCase(Locale.ROOT);
        for (String pattern : patterns) {
            if (pattern != null && !pattern.isBlank() && lower.contains(pattern.trim().toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    public static boolean hasAnyAuthorizedRole(Collection<String> memberRoles, Collection<String> allowedRoles) {
        if (memberRoles == null || memberRoles.isEmpty() || allowedRoles == null || allowedRoles.isEmpty()) {
            return false;
        }
        for (String role : memberRoles) {
            if (role != null && !role.isBlank() && allowedRoles.contains(role.trim())) {
                return true;
            }
        }
        return false;
    }

    public static List<String> chunkMessage(String text, int maxLength) {
        List<String> chunks = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            return chunks;
        }
        int limit = Math.max(16, Math.min(MAX_DISCORD_MESSAGE_LENGTH, maxLength));
        String remaining = text;
        while (remaining.length() > limit) {
            int split = remaining.lastIndexOf('\n', limit);
            if (split <= limit / 3) {
                split = remaining.lastIndexOf(' ', limit);
            }
            if (split <= 0) {
                split = limit;
            }
            String part = remaining.substring(0, split).stripTrailing();
            if (!part.isEmpty()) {
                chunks.add(part);
            }
            remaining = remaining.substring(split).stripLeading();
        }
        if (!remaining.isEmpty()) {
            chunks.add(remaining);
        }
        return chunks;
    }

    public static String truncate(String text, int maxLength) {
        if (text == null) {
            return "";
        }
        if (maxLength <= 0 || text.length() <= maxLength) {
            return text;
        }
        return text.substring(0, maxLength);
    }

    public static String generateLinkCode() {
        StringBuilder sb = new StringBuilder(LINK_CODE_LENGTH);
        for (int i = 0; i < LINK_CODE_LENGTH; i++) {
            int idx = SECURE_RANDOM.nextInt(LINK_CODE_ALPHABET.length());
            sb.append(LINK_CODE_ALPHABET.charAt(idx));
        }
        return sb.toString();
    }

    public static String normalizeLinkCode(String input) {
        if (input == null) {
            return "";
        }
        return input.trim().toUpperCase(Locale.ROOT);
    }
}
