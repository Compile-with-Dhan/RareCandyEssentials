package com.rarecandy.essentials.service;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

public final class SignLineParser {

    public static final Set<String> SUPPORTED_TYPES = Set.of(
            "buy", "sell", "balance", "free", "disposal", "kit", "warp",
            "heal", "repair", "time", "weather", "gamemode", "enchant", "mail", "spawnmob", "trade"
    );

    public record TradeSpec(
            boolean offeredIsMoney,
            BigDecimal offeredMoney,
            int offeredAmount,
            String offeredItemId,
            boolean requestedIsMoney,
            BigDecimal requestedMoney,
            int requestedAmount,
            String requestedItemId,
            int stock
    ) {
    }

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
        if ("trade".equals(type)) {
            if (parseTradeSpec(l2, l3).isEmpty()) {
                return Optional.empty();
            }
            return Optional.of(new ParsedSign(type, raw1.trim(), l2, l3, l4, CostSpec.FREE));
        }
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

    public static Optional<TradeSpec> parseTradeSpec(String rawLine2, String rawLine3) {
        if (rawLine2 == null || rawLine2.isBlank() || rawLine3 == null || rawLine3.isBlank()) {
            return Optional.empty();
        }
        String l2 = rawLine2.trim();
        String l3 = rawLine3.trim();
        int lastColon = l3.lastIndexOf(':');
        if (lastColon <= 0 || lastColon == l3.length() - 1) {
            return Optional.empty();
        }
        String stockStr = l3.substring(lastColon + 1).trim();
        int stock;
        try {
            stock = Integer.parseInt(stockStr);
            if (stock < 0) {
                return Optional.empty();
            }
        } catch (NumberFormatException ex) {
            return Optional.empty();
        }
        String reqPart = l3.substring(0, lastColon).trim();

        boolean offeredMoney = l2.startsWith("$");
        BigDecimal offAmt = BigDecimal.ZERO;
        int offCount = 0;
        String offItem = "";
        if (offeredMoney) {
            Optional<BigDecimal> parsed = EconomyService.parseAmount(l2.substring(1));
            if (parsed.isEmpty()) {
                return Optional.empty();
            }
            offAmt = parsed.get();
        } else {
            String[] p = l2.split("\\s+", 2);
            if (p.length != 2) {
                return Optional.empty();
            }
            offCount = parsePositiveInt(p[0]);
            offItem = p[1].trim().toLowerCase(Locale.ROOT);
            if (offCount <= 0 || offItem.isEmpty()) {
                return Optional.empty();
            }
        }

        boolean reqMoney = reqPart.startsWith("$");
        BigDecimal reqAmt = BigDecimal.ZERO;
        int reqCount = 0;
        String reqItem = "";
        if (reqMoney) {
            Optional<BigDecimal> parsed = EconomyService.parseAmount(reqPart.substring(1));
            if (parsed.isEmpty()) {
                return Optional.empty();
            }
            reqAmt = parsed.get();
        } else {
            String[] p = reqPart.split("\\s+", 2);
            if (p.length != 2) {
                return Optional.empty();
            }
            reqCount = parsePositiveInt(p[0]);
            reqItem = p[1].trim().toLowerCase(Locale.ROOT);
            if (reqCount <= 0 || reqItem.isEmpty()) {
                return Optional.empty();
            }
        }

        return Optional.of(new TradeSpec(offeredMoney, offAmt, offCount, offItem, reqMoney, reqAmt, reqCount, reqItem, stock));
    }

    public static String formatTradeLine3(TradeSpec spec, int newStock) {
        String reqPart = spec.requestedIsMoney()
                ? "$" + spec.requestedMoney().stripTrailingZeros().toPlainString()
                : spec.requestedAmount() + " " + spec.requestedItemId();
        return reqPart + ":" + Math.max(0, newStock);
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
