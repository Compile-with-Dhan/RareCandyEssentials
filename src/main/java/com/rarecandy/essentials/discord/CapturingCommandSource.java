package com.rarecandy.essentials.discord;

import com.rarecandy.rarecandyapi.util.ColorUtils;
import net.minecraft.commands.CommandSource;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

public final class CapturingCommandSource implements CommandSource {

    public static final String NO_OUTPUT_MESSAGE = "(Command executed with no output)";
    private static final String TRUNCATED_SUFFIX = "\n... (truncated)";
    private static final Pattern PASSWORD_KV_PATTERN = Pattern.compile("(?i)(password\\s*[:=]\\s*)(\\S+)");
    private static final Pattern JDBC_PASSWORD_PATTERN = Pattern.compile("(?i)(jdbc:[^\\s\"']*?password=)([^&;\\s\"']+)");

    private final List<String> lines = Collections.synchronizedList(new ArrayList<>());

    @Override
    public void sendSystemMessage(Component message) {
        if (message == null) {
            return;
        }
        String raw = message.getString();
        if (raw == null) {
            return;
        }
        String stripped = ColorUtils.stripColors(raw).trim();
        if (!stripped.isEmpty()) {
            lines.add(stripped);
        }
    }

    @Override
    public boolean acceptsSuccess() {
        return true;
    }

    @Override
    public boolean acceptsFailure() {
        return true;
    }

    @Override
    public boolean shouldInformAdmins() {
        return true;
    }

    public List<String> snapshotLines() {
        synchronized (lines) {
            return new ArrayList<>(lines);
        }
    }

    public static String formatOutput(List<String> rawLines, int maxLength) {
        return formatOutput(rawLines, maxLength, "");
    }

    public static String formatOutput(List<String> rawLines, int maxLength, String botToken, String... webhookUrls) {
        int clampedMax = Math.max(200, Math.min(1900, maxLength));
        if (rawLines == null || rawLines.isEmpty()) {
            return NO_OUTPUT_MESSAGE;
        }
        List<String> cleaned = new ArrayList<>();
        for (String line : rawLines) {
            if (line == null) {
                continue;
            }
            String stripped = ColorUtils.stripColors(line).trim();
            if (!stripped.isEmpty()) {
                cleaned.add(stripped);
            }
        }
        if (cleaned.isEmpty()) {
            return NO_OUTPUT_MESSAGE;
        }
        String joined = String.join("\n", cleaned);
        String redacted = DiscordSanitizer.redactSecrets(joined, botToken, webhookUrls);
        redacted = PASSWORD_KV_PATTERN.matcher(redacted).replaceAll("$1[REDACTED]");
        redacted = JDBC_PASSWORD_PATTERN.matcher(redacted).replaceAll("$1[REDACTED]");
        redacted = redacted.replace("```", "'''");

        String prefix = "```text\n";
        String suffix = "\n```";
        int bodyLimit = clampedMax - prefix.length() - suffix.length();
        if (bodyLimit < 32) {
            bodyLimit = 32;
        }
        if (redacted.length() > bodyLimit) {
            int trimTo = Math.max(0, bodyLimit - TRUNCATED_SUFFIX.length());
            redacted = redacted.substring(0, trimTo) + TRUNCATED_SUFFIX;
        }
        return prefix + redacted + suffix;
    }
}
