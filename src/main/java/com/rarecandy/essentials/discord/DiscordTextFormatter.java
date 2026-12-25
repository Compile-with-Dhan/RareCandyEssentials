package com.rarecandy.essentials.discord;

import com.rarecandy.essentials.chat.RankPlaceholderResolver;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class DiscordTextFormatter {

    public static final int MAX_WEBHOOK_USERNAME_LENGTH = 80;
    public static final int MAX_GUILD_NICKNAME_LENGTH = 32;

    private static final Pattern BUNGEE_HEX_PATTERN = Pattern.compile("(?i)\\u00A7x(?:\\u00A7[0-9a-f]){6}");
    private static final Pattern AMP_BUNGEE_HEX_PATTERN = Pattern.compile("(?i)&x(?:&[0-9a-f]){6}");
    private static final Pattern ANGLE_HEX_PATTERN = Pattern.compile("(?i)<#[0-9a-f]{6}>");
    private static final Pattern AMP_HEX_PATTERN = Pattern.compile("(?i)&#[0-9a-f]{6}");
    private static final Pattern LEGACY_CODE_PATTERN = Pattern.compile("(?i)[&\\u00A7][0-9a-fk-or]");
    private static final Pattern EMPTY_MINIMESSAGE_PATTERN = Pattern.compile("(?i)</?(?:color|reset|bold|italic|underlined|strikethrough|obfuscated|gradient|rainbow)(?::[^>]*)?>");
    private static final Pattern MULTI_SPACE_PATTERN = Pattern.compile("\\s{2,}");
    private static final Pattern BOLD_LEADING_SPACE = Pattern.compile("\\*\\*\\s+");
    private static final Pattern BOLD_TRAILING_SPACE = Pattern.compile("\\s+\\*\\*");
    private static final Pattern FORBIDDEN_WEBHOOK_DISCORD = Pattern.compile("(?i)discord");
    private static final Pattern FORBIDDEN_WEBHOOK_CLYDE = Pattern.compile("(?i)clyde");
    private static final Pattern TOKEN_BEFORE_NAME = Pattern.compile("(\\{(?:rank|prefix|suffix)\\})(\\{(?:displayname|player)\\})");

    private DiscordTextFormatter() {
    }

    public static String stripMinecraftFormatting(String input) {
        if (input == null || input.isEmpty()) {
            return "";
        }
        String out = BUNGEE_HEX_PATTERN.matcher(input).replaceAll("");
        out = AMP_BUNGEE_HEX_PATTERN.matcher(out).replaceAll("");
        out = ANGLE_HEX_PATTERN.matcher(out).replaceAll("");
        out = AMP_HEX_PATTERN.matcher(out).replaceAll("");
        out = LEGACY_CODE_PATTERN.matcher(out).replaceAll("");
        out = EMPTY_MINIMESSAGE_PATTERN.matcher(out).replaceAll("");
        out = MULTI_SPACE_PATTERN.matcher(out).replaceAll(" ").trim();
        return out;
    }

    public static String formatOutboundText(
            String template,
            String prefix,
            String suffix,
            String group,
            String player,
            String displayName,
            String message
    ) {
        String tpl = (template == null || template.isBlank())
                ? "{rank}{displayname}: {message}"
                : template;
        String safePrefix = cleanPartWithTrailingSpace(prefix);
        String safeSuffix = cleanPartWithLeadingSpace(suffix);
        String safeRank = stripMinecraftFormatting(RankPlaceholderResolver.resolveRank(prefix, suffix));
        String safeGroup = stripMinecraftFormatting(group);
        String safePlayer = stripMinecraftFormatting(player);
        String safeDisplay = stripMinecraftFormatting(displayName);
        if (safeDisplay.isEmpty()) {
            safeDisplay = safePlayer;
        }
        String safeMessage = message != null ? message.trim() : "";

        String spaced = ensureSpaceBeforeName(tpl, safeRank, safePrefix, safeSuffix);
        String rendered = spaced
                .replace("{rank}", safeRank)
                .replace("{prefix}", safePrefix)
                .replace("{suffix}", safeSuffix)
                .replace("{group}", safeGroup)
                .replace("{player}", safePlayer)
                .replace("{displayname}", safeDisplay)
                .replace("{message}", safeMessage);

        rendered = MULTI_SPACE_PATTERN.matcher(rendered).replaceAll(" ");
        rendered = BOLD_LEADING_SPACE.matcher(rendered).replaceAll("**");
        rendered = BOLD_TRAILING_SPACE.matcher(rendered).replaceAll("**");
        return rendered.trim();
    }

    public static String formatWebhookUsername(
            String template,
            String prefix,
            String suffix,
            String group,
            String player,
            String displayName
    ) {
        String tpl = (template == null || template.isBlank())
                ? "{rank}{displayname}"
                : template;
        String safePrefix = cleanPartWithTrailingSpace(prefix);
        String safeSuffix = cleanPartWithLeadingSpace(suffix);
        String safeRank = stripMinecraftFormatting(RankPlaceholderResolver.resolveRank(prefix, suffix));
        String safeGroup = stripMinecraftFormatting(group);
        String safePlayer = sanitizeWebhookForbidden(stripMinecraftFormatting(player));
        String safeDisplay = stripMinecraftFormatting(displayName);
        if (safeDisplay.isEmpty()) {
            safeDisplay = stripMinecraftFormatting(player);
        }

        String spaced = ensureSpaceBeforeName(tpl, safeRank, safePrefix, safeSuffix);
        String rendered = spaced
                .replace("{rank}", safeRank)
                .replace("{prefix}", safePrefix)
                .replace("{suffix}", safeSuffix)
                .replace("{group}", safeGroup)
                .replace("{player}", stripMinecraftFormatting(player))
                .replace("{displayname}", safeDisplay);

        rendered = sanitizeWebhookForbidden(stripMinecraftFormatting(rendered));
        if (rendered.isEmpty()) {
            rendered = safePlayer.isEmpty() ? "Player" : safePlayer;
        }
        return clamp(rendered, MAX_WEBHOOK_USERNAME_LENGTH);
    }

    public static String formatDiscordNickname(
            String template,
            String prefix,
            String suffix,
            String group,
            String player,
            String displayName
    ) {
        String tpl = (template == null || template.isBlank())
                ? "{player}"
                : template;
        String safePrefix = cleanPartWithTrailingSpace(prefix);
        String safeSuffix = cleanPartWithLeadingSpace(suffix);
        String safeRank = stripMinecraftFormatting(RankPlaceholderResolver.resolveRank(prefix, suffix));
        String safeGroup = stripMinecraftFormatting(group);
        String safePlayer = stripMinecraftFormatting(player);
        String safeDisplay = stripMinecraftFormatting(displayName);
        if (safeDisplay.isEmpty()) {
            safeDisplay = safePlayer;
        }

        String spaced = ensureSpaceBeforeName(tpl, safeRank, safePrefix, safeSuffix);
        String rendered = spaced
                .replace("{rank}", safeRank)
                .replace("{prefix}", safePrefix)
                .replace("{suffix}", safeSuffix)
                .replace("{group}", safeGroup)
                .replace("{player}", safePlayer)
                .replace("{displayname}", safeDisplay);

        rendered = stripMinecraftFormatting(rendered);
        if (rendered.isEmpty()) {
            rendered = safePlayer;
        }
        return clamp(rendered, MAX_GUILD_NICKNAME_LENGTH);
    }

    private static String ensureSpaceBeforeName(String tpl, String rank, String prefix, String suffix) {
        Matcher matcher = TOKEN_BEFORE_NAME.matcher(tpl);
        StringBuffer sb = new StringBuffer();
        while (matcher.find()) {
            String token = matcher.group(1);
            String nameToken = matcher.group(2);
            String value = switch (token) {
                case "{rank}" -> rank;
                case "{prefix}" -> prefix;
                case "{suffix}" -> suffix;
                default -> "";
            };
            String replacement = (!value.isEmpty() && !Character.isWhitespace(value.charAt(value.length() - 1)))
                    ? token + " " + nameToken
                    : token + nameToken;
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    private static String cleanPartWithTrailingSpace(String raw) {
        String stripped = stripMinecraftFormatting(raw);
        if (stripped.isEmpty()) {
            return "";
        }
        boolean hadTrailingSpace = raw != null && Character.isWhitespace(raw.charAt(raw.length() - 1));
        return hadTrailingSpace ? stripped + " " : stripped;
    }

    private static String cleanPartWithLeadingSpace(String raw) {
        String stripped = stripMinecraftFormatting(raw);
        if (stripped.isEmpty()) {
            return "";
        }
        boolean hadLeadingSpace = raw != null && Character.isWhitespace(raw.charAt(0));
        return hadLeadingSpace ? " " + stripped : stripped;
    }

    private static String sanitizeWebhookForbidden(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        String out = raw.replace("```", "");
        out = FORBIDDEN_WEBHOOK_DISCORD.matcher(out).replaceAll("D-iscord");
        out = FORBIDDEN_WEBHOOK_CLYDE.matcher(out).replaceAll("C-lyde");
        return MULTI_SPACE_PATTERN.matcher(out).replaceAll(" ").trim();
    }

    private static String clamp(String text, int maxLength) {
        if (text.length() <= maxLength) {
            return text;
        }
        return text.substring(0, maxLength).trim();
    }
}
