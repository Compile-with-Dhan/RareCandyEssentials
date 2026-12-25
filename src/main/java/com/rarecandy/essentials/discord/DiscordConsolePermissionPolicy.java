package com.rarecandy.essentials.discord;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

public final class DiscordConsolePermissionPolicy {

    private static final Pattern MULTI_SPACE_PATTERN = Pattern.compile("\\s+");

    public enum Decision {
        ALLOWED,
        DENIED_BLOCKED,
        DENIED_NO_ROLE,
        DENIED_COMMAND_NOT_ALLOWED
    }

    public record EvaluationResult(
            Decision decision,
            String matchedRoleId,
            String matchedRule,
            String rootCommand
    ) {
        public boolean allowed() {
            return decision == Decision.ALLOWED;
        }
    }

    private DiscordConsolePermissionPolicy() {
    }

    public static String normalizeCommand(String rawCommand) {
        if (rawCommand == null) {
            return "";
        }
        String trimmed = rawCommand.trim();
        while (trimmed.startsWith("/")) {
            trimmed = trimmed.substring(1).trim();
        }
        if (trimmed.isEmpty()) {
            return "";
        }
        return MULTI_SPACE_PATTERN.matcher(trimmed).replaceAll(" ").toLowerCase(Locale.ROOT);
    }

    public static String extractRootCommand(String rawCommand) {
        String normalized = normalizeCommand(rawCommand);
        if (normalized.isEmpty()) {
            return "";
        }
        int spaceIdx = normalized.indexOf(' ');
        return spaceIdx < 0 ? normalized : normalized.substring(0, spaceIdx);
    }

    public static boolean matchesRule(String normalizedCommand, String rawRule) {
        String cmd = normalizeCommand(normalizedCommand);
        String rule = normalizeCommand(rawRule);
        if (cmd.isEmpty() || rule.isEmpty()) {
            return false;
        }
        if ("*".equals(rule)) {
            return true;
        }
        return cmd.equals(rule) || cmd.startsWith(rule + " ");
    }

    public static EvaluationResult evaluate(
            List<String> authorRoleIds,
            String rawCommand,
            Map<String, List<String>> rolePermissions,
            List<String> globalBlockedCommands
    ) {
        String normalized = normalizeCommand(rawCommand);
        String root = extractRootCommand(rawCommand);

        if (globalBlockedCommands != null) {
            for (String blocked : globalBlockedCommands) {
                if (matchesRule(normalized, blocked)) {
                    return new EvaluationResult(
                            Decision.DENIED_BLOCKED,
                            "",
                            normalizeCommand(blocked),
                            root
                    );
                }
            }
        }

        boolean hasMappedRole = false;
        if (authorRoleIds != null && !authorRoleIds.isEmpty()
                && rolePermissions != null && !rolePermissions.isEmpty()) {
            for (String rawRoleId : authorRoleIds) {
                if (rawRoleId == null || rawRoleId.isBlank()) {
                    continue;
                }
                String roleId = rawRoleId.trim();
                if (!rolePermissions.containsKey(roleId)) {
                    continue;
                }
                hasMappedRole = true;
                List<String> rules = rolePermissions.get(roleId);
                if (rules == null) {
                    continue;
                }
                for (String rule : rules) {
                    if (matchesRule(normalized, rule)) {
                        return new EvaluationResult(
                                Decision.ALLOWED,
                                roleId,
                                normalizeCommand(rule),
                                root
                        );
                    }
                }
            }
        }

        if (!hasMappedRole) {
            return new EvaluationResult(Decision.DENIED_NO_ROLE, "", "", root);
        }
        return new EvaluationResult(Decision.DENIED_COMMAND_NOT_ALLOWED, "", "", root);
    }
}
