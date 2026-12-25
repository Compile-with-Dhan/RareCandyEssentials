package com.rarecandy.essentials.customcmd;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class CustomCommandValidator {

    private static final Pattern VALID_COMMAND_NAME = Pattern.compile("^[a-z0-9_-]{1,32}$");
    private static final Pattern VALID_WORD = Pattern.compile("^[A-Za-z0-9_.:-]+$");
    private static final Pattern VALID_PLAYER_TOKEN = Pattern.compile("^[A-Za-z0-9_]{1,16}$");
    private static final Pattern INT_SPEC = Pattern.compile("^int\\((-?\\d+)\\.\\.(-?\\d+)\\)$");
    private static final Pattern SELECTOR_PATTERN = Pattern.compile("(^|\\s)@[aeprs]($|\\s|\\[)");
    private static final Set<String> RESERVED_NAMES = Set.of("ess", "rarecandyessentials");

    public enum ArgType {
        PLAYER,
        INT,
        WORD,
        GREEDY
    }

    public record ArgSpec(String name, ArgType type, int min, int max) {
    }

    public record ExecutionContext(
            String playerName,
            UUID uuid,
            String worldId,
            int x,
            int y,
            int z,
            List<String> args
    ) {
    }

    public record ValidationResult(boolean valid, String sanitizedValue, String error) {
        public static ValidationResult ok(String value) {
            return new ValidationResult(true, value, "");
        }

        public static ValidationResult fail(String error) {
            return new ValidationResult(false, "", error);
        }
    }

    private CustomCommandValidator() {
    }

    public static boolean isValidCommandName(String raw) {
        if (raw == null || raw.isBlank()) {
            return false;
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        if (RESERVED_NAMES.contains(normalized)) {
            return false;
        }
        return VALID_COMMAND_NAME.matcher(normalized).matches();
    }

    public static Optional<ArgSpec> parseArgSpec(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        String trimmed = raw.trim();
        int colon = trimmed.indexOf(':');
        if (colon <= 0 || colon >= trimmed.length() - 1) {
            return Optional.empty();
        }
        String name = trimmed.substring(0, colon).trim().toLowerCase(Locale.ROOT);
        if (!VALID_WORD.matcher(name).matches()) {
            return Optional.empty();
        }
        String typeStr = trimmed.substring(colon + 1).trim().toLowerCase(Locale.ROOT);
        if ("player".equals(typeStr)) {
            return Optional.of(new ArgSpec(name, ArgType.PLAYER, 0, 0));
        }
        if ("word".equals(typeStr)) {
            return Optional.of(new ArgSpec(name, ArgType.WORD, 0, 0));
        }
        if ("greedy".equals(typeStr)) {
            return Optional.of(new ArgSpec(name, ArgType.GREEDY, 0, 0));
        }
        if ("int".equals(typeStr)) {
            return Optional.of(new ArgSpec(name, ArgType.INT, Integer.MIN_VALUE, Integer.MAX_VALUE));
        }
        Matcher matcher = INT_SPEC.matcher(typeStr);
        if (matcher.matches()) {
            try {
                int min = Integer.parseInt(matcher.group(1));
                int max = Integer.parseInt(matcher.group(2));
                if (min > max) {
                    return Optional.empty();
                }
                return Optional.of(new ArgSpec(name, ArgType.INT, min, max));
            } catch (NumberFormatException ex) {
                return Optional.empty();
            }
        }
        return Optional.empty();
    }

    public static ValidationResult validateArg(ArgSpec spec, String rawValue, boolean allowSelectors) {
        if (spec == null) {
            return ValidationResult.fail("Invalid argument specification.");
        }
        if (rawValue == null) {
            return ValidationResult.fail("Missing argument '" + spec.name() + "'.");
        }
        if (containsControlChars(rawValue)) {
            return ValidationResult.fail("Argument '" + spec.name() + "' contains disallowed control characters.");
        }
        String trimmed = rawValue.trim();
        if (trimmed.isEmpty()) {
            return ValidationResult.fail("Argument '" + spec.name() + "' cannot be blank.");
        }
        return switch (spec.type()) {
            case PLAYER -> {
                if (containsSelector(trimmed)) {
                    yield ValidationResult.fail("Target selectors are not allowed for '" + spec.name() + "'.");
                }
                if (!VALID_PLAYER_TOKEN.matcher(trimmed).matches()) {
                    yield ValidationResult.fail("Invalid player name '" + trimmed + "' for '" + spec.name() + "'.");
                }
                yield ValidationResult.ok(trimmed);
            }
            case INT -> {
                int value;
                try {
                    value = Integer.parseInt(trimmed);
                } catch (NumberFormatException ex) {
                    yield ValidationResult.fail("Expected integer for '" + spec.name() + "', got '" + trimmed + "'.");
                }
                if (value < spec.min() || value > spec.max()) {
                    yield ValidationResult.fail("Argument '" + spec.name() + "' must be between "
                            + spec.min() + " and " + spec.max() + ".");
                }
                yield ValidationResult.ok(String.valueOf(value));
            }
            case WORD -> {
                if (!VALID_WORD.matcher(trimmed).matches()) {
                    yield ValidationResult.fail("Argument '" + spec.name() + "' contains invalid characters.");
                }
                yield ValidationResult.ok(trimmed);
            }
            case GREEDY -> {
                if (!allowSelectors && containsSelector(trimmed)) {
                    yield ValidationResult.fail("Target selectors (@a, @e, @p, @r, @s) are blocked for '" + spec.name() + "'.");
                }
                yield ValidationResult.ok(trimmed);
            }
        };
    }

    public static boolean containsControlChars(String value) {
        if (value == null) {
            return false;
        }
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '\r' || c == '\n' || c == '\0' || (c < 0x20 && c != '\t')) {
                return true;
            }
        }
        return false;
    }

    public static boolean containsSelector(String value) {
        if (value == null || value.isEmpty()) {
            return false;
        }
        return SELECTOR_PATTERN.matcher(value).find();
    }

    public static String renderExecutionLine(String template, ExecutionContext ctx) {
        if (template == null) {
            return "";
        }
        String out = template.trim();
        if (out.startsWith("/")) {
            out = out.substring(1).trim();
        }
        if (ctx != null) {
            out = out.replace("{player}", ctx.playerName() != null ? ctx.playerName() : "");
            out = out.replace("{uuid}", ctx.uuid() != null ? ctx.uuid().toString() : "");
            out = out.replace("{world}", ctx.worldId() != null ? ctx.worldId() : "");
            out = out.replace("{x}", String.valueOf(ctx.x()));
            out = out.replace("{y}", String.valueOf(ctx.y()));
            out = out.replace("{z}", String.valueOf(ctx.z()));
            List<String> args = ctx.args() != null ? ctx.args() : List.of();
            for (int i = 0; i < args.size(); i++) {
                out = out.replace("{arg" + (i + 1) + "}", args.get(i));
            }
            out = out.replace("{args}", String.join(" ", args));
        }
        return out;
    }

    public static boolean canBypassBattle(boolean blockInBattle, boolean playerInBattle, boolean bypassBattle) {
        if (!blockInBattle) {
            return true;
        }
        return !playerInBattle || bypassBattle;
    }
}
