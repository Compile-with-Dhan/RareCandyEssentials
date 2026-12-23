package com.rarecandy.essentials.service;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

public final class SignLineParser {

    public static final Set<String> SUPPORTED_TYPES = Set.of(
            "buy", "sell", "balance", "free", "disposal", "kit", "warp",
            "heal", "repair", "time", "weather", "gamemode", "enchant", "mail", "spawnmob"
    );

    public record CostSpec(BigDecimal amount, String currency) {
        public static final CostSpec FREE = new CostSpec(BigDecimal.ZERO, "");

        public boolean hasCost() {
            return amount != null && amount.compareTo(BigDecimal.ZERO) > 0;
        }
    }

    public record ParsedSign(
            String signType,
            String line1,
            String line2,
            String line3,
            String line4,
            CostSpec cost
    ) {
    }

    private SignLineParser() {
    }

    public static Optional<String> parseHeaderType(String rawLine1) {
        if (rawLine1 == null) {
            return Optional.empty();
        }
        String trimmed = rawLine1.trim();
        if (!trimmed.startsWith("[") || !trimmed.endsWith("]") || trimmed.length() < 3) {
            return Optional.empty();
        }
        String inner = trimmed.substring(1, trimmed.length() - 1).trim().toLowerCase(Locale.ROOT);
        if (SUPPORTED_TYPES.contains(inner)) {
            return Optional.of(inner);
        }
        return Optional.empty();
    }

    public static Optional<CostSpec> parseOptionalCost(String rawLine4) {
        if (rawLine4 == null || rawLine4.isBlank()) {
            return Optional.of(CostSpec.FREE);
        }
        String trimmed = rawLine4.trim();
        if (trimmed.startsWith("$")) {
            trimmed = trimmed.substring(1).trim();
        }
        String[] parts = trimmed.split("\\s+", 2);
        Optional<BigDecimal> amountOpt = EconomyService.parseAmount(parts[0]);
        if (amountOpt.isEmpty()) {
            return Optional.empty();
        }
        String currency = parts.length > 1 ? parts[1].trim().toLowerCase(Locale.ROOT) : "";
        return Optional.of(new CostSpec(amountOpt.get(), currency));
    }

    public static Optional<ParsedSign> parse(String raw1, String raw2, String raw3, String raw4) {
        Optional<String> typeOpt = parseHeaderType(raw1);
        if (typeOpt.isEmpty()) {
            return Optional.empty();
        }
        String type = typeOpt.get();
        String l2 = raw2 == null ? "" : raw2.trim();
        String l3 = raw3 == null ? "" : raw3.trim();
        String l4 = raw4 == null ? "" : raw4.trim();
        Optional<CostSpec> costOpt = parseOptionalCost(l4);
        if (costOpt.isEmpty()) {
            return Optional.empty();
        }
        CostSpec cost = costOpt.get();

        boolean valid = switch (type) {
            case "buy" -> parsePositiveInt(l2) > 0 && !l3.isEmpty() && cost.hasCost();
            case "sell" -> (l2.equalsIgnoreCase("all") || parsePositiveInt(l2) > 0) && !l3.isEmpty();
            case "balance", "disposal", "heal", "mail" -> true;
            case "free", "kit", "warp", "time", "weather", "gamemode" -> !l2.isEmpty();
            case "repair" -> l2.isEmpty() || l2.equalsIgnoreCase("hand") || l2.equalsIgnoreCase("all");
            case "enchant" -> !l2.isEmpty() && l3.contains(":");
            case "spawnmob" -> parsePositiveInt(l2) > 0 && !l3.isEmpty();
            default -> false;
        };

        if (!valid) {
            return Optional.empty();
        }
        return Optional.of(new ParsedSign(type, raw1.trim(), l2, l3, l4, cost));
    }

    public static int parsePositiveInt(String raw) {
        if (raw == null || raw.isBlank()) {
            return -1;
        }
        try {
            int val = Integer.parseInt(raw.trim());
            return val > 0 ? val : -1;
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    public static String formatHeaderDisplay(String signType) {
        String cap = signType.substring(0, 1).toUpperCase(Locale.ROOT) + signType.substring(1);
        return "&1&l[" + cap + "]";
    }
}
