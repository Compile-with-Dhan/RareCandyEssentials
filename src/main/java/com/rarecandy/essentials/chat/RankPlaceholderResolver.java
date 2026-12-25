package com.rarecandy.essentials.chat;

import com.rarecandy.essentials.discord.DiscordTextFormatter;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class RankPlaceholderResolver {

    private static final Pattern MULTI_SPACE_PATTERN = Pattern.compile(" {2,}");
    private static final Pattern TOKEN_BEFORE_NAME = Pattern.compile(
            "(\\{(?:rank|prefix|suffix)\\})((?:[&\\u00A7][0-9a-fk-or]|&#[0-9a-fA-F]{6}|<#[0-9a-fA-F]{6}>)*)(\\{(?:displayname|player)\\})"
    );
    private static final Pattern LEADING_FORMAT_SPACE = Pattern.compile(
            "^((?:[&\\u00A7][0-9a-fk-or]|&#[0-9a-fA-F]{6}|<#[0-9a-fA-F]{6}>)*)\\s+"
    );

    private RankPlaceholderResolver() {
    }

    public static String resolveRank(String prefix, String suffix) {
        String cleanSuffix = suffix != null ? suffix.trim() : "";
        if (!DiscordTextFormatter.stripMinecraftFormatting(cleanSuffix).isEmpty()) {
            return cleanSuffix;
        }
        String cleanPrefix = prefix != null ? prefix.trim() : "";
        if (!DiscordTextFormatter.stripMinecraftFormatting(cleanPrefix).isEmpty()) {
            return cleanPrefix;
        }
        return "";
    }

    public static String resolvePlainRank(String prefix, String suffix) {
        return DiscordTextFormatter.stripMinecraftFormatting(resolveRank(prefix, suffix));
    }

    public static String formatTemplate(
            String template,
            String prefix,
            String suffix,
            String group,
            String player,
            String displayName,
            String message
    ) {
        String tpl = (template == null || template.isBlank())
                ? "{rank}&r&f{displayname}&7: &f{message}"
                : template;
        String safePrefix = prefix != null ? prefix : "";
        String safeSuffix = suffix != null ? suffix : "";
        String safeRank = resolveRank(safePrefix, safeSuffix);
        String safeGroup = group != null ? group : "";
        String safePlayer = player != null ? player : "";
        String safeDisplay = (displayName != null && !displayName.isBlank()) ? displayName : safePlayer;
        String safeMessage = message != null ? message : "";

        Matcher matcher = TOKEN_BEFORE_NAME.matcher(tpl);
        StringBuffer spaced = new StringBuffer();
        while (matcher.find()) {
            String token = matcher.group(1);
            String middleCodes = matcher.group(2);
            String nameToken = matcher.group(3);
            String tokenValue = switch (token) {
                case "{rank}" -> safeRank;
                case "{prefix}" -> safePrefix;
                case "{suffix}" -> safeSuffix;
                default -> "";
            };
            String replacement = needsSpaceAfter(tokenValue)
                    ? token + " " + middleCodes + nameToken
                    : token + middleCodes + nameToken;
            matcher.appendReplacement(spaced, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(spaced);

        String rendered = spaced.toString()
                .replace("{rank}", safeRank)
                .replace("{prefix}", safePrefix)
                .replace("{suffix}", safeSuffix)
                .replace("{group}", safeGroup)
                .replace("{player}", safePlayer)
                .replace("{displayname}", safeDisplay)
                .replace("{message}", safeMessage);

        rendered = MULTI_SPACE_PATTERN.matcher(rendered).replaceAll(" ");
        if (safeRank.isEmpty() && (tpl.startsWith("{rank}") || tpl.startsWith("{prefix}") || tpl.startsWith("{suffix}"))) {
            Matcher leading = LEADING_FORMAT_SPACE.matcher(rendered);
            if (leading.find()) {
                rendered = leading.group(1) + rendered.substring(leading.end());
            }
        }
        return rendered;
    }

    public static boolean needsSpaceAfter(String tokenValue) {
        if (tokenValue == null || tokenValue.isEmpty()) {
            return false;
        }
        if (DiscordTextFormatter.stripMinecraftFormatting(tokenValue).isEmpty()) {
            return false;
        }
        return !Character.isWhitespace(tokenValue.charAt(tokenValue.length() - 1));
    }
}
