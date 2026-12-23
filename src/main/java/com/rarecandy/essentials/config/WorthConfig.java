package com.rarecandy.essentials.config;

import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

public final class WorthConfig {

    public static final String WORTH_FILE_NAME = "worth.json";
    private static final Logger LOGGER = LogUtils.getLogger();

    private static final AtomicReference<WorthSnapshot> SNAPSHOT = new AtomicReference<>(WorthSnapshot.defaults());

    private WorthConfig() {
    }

    public static WorthSnapshot get() {
        return SNAPSHOT.get();
    }

    public static WorthSnapshot load(Path configRootDir) {
        Path file = resolveWorthFile(configRootDir);
        RawWorth raw = SafeJsonConfigLoader.loadOrCreate(file, RawWorth.class, RawWorth::defaults);
        WorthSnapshot snapshot = WorthSnapshot.fromRaw(raw);
        SNAPSHOT.set(snapshot);
        return snapshot;
    }

    public static boolean save(Path configRootDir, WorthSnapshot snapshot) {
        if (configRootDir == null || snapshot == null) {
            return false;
        }
        Path file = resolveWorthFile(configRootDir);
        boolean ok = SafeJsonConfigLoader.save(file, RawWorth.fromSnapshot(snapshot));
        if (ok) {
            SNAPSHOT.set(snapshot);
        }
        return ok;
    }

    public static Path resolveWorthFile(Path configRootDir) {
        return EssentialsConfig.resolveModDir(configRootDir).resolve(WORTH_FILE_NAME);
    }

    public static Map<String, String> defaultPrices() {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("minecraft:cobblestone", "1.00");
        map.put("minecraft:stone", "2.00");
        map.put("minecraft:dirt", "0.50");
        map.put("minecraft:oak_log", "4.00");
        map.put("minecraft:birch_log", "4.00");
        map.put("minecraft:spruce_log", "4.00");
        map.put("minecraft:coal", "5.00");
        map.put("minecraft:raw_iron", "10.00");
        map.put("minecraft:iron_ingot", "15.00");
        map.put("minecraft:raw_copper", "5.00");
        map.put("minecraft:copper_ingot", "8.00");
        map.put("minecraft:raw_gold", "18.00");
        map.put("minecraft:gold_ingot", "25.00");
        map.put("minecraft:redstone", "4.00");
        map.put("minecraft:lapis_lazuli", "6.00");
        map.put("minecraft:diamond", "125.00");
        map.put("minecraft:emerald", "100.00");
        map.put("minecraft:netherite_ingot", "500.00");
        map.put("minecraft:wheat", "3.00");
        map.put("minecraft:carrot", "2.50");
        map.put("minecraft:potato", "2.50");
        map.put("minecraft:sugar_cane", "3.00");
        map.put("minecraft:cactus", "2.00");
        map.put("minecraft:pumpkin", "6.00");
        map.put("minecraft:melon_slice", "1.50");
        return map;
    }

    public static class RawWorth {
        public Map<String, String> prices;

        public static RawWorth defaults() {
            return fromSnapshot(WorthSnapshot.defaults());
        }

        public static RawWorth fromSnapshot(WorthSnapshot s) {
            RawWorth raw = new RawWorth();
            raw.prices = new LinkedHashMap<>();
            for (Map.Entry<String, BigDecimal> entry : s.prices().entrySet()) {
                raw.prices.put(entry.getKey(), entry.getValue().stripTrailingZeros().toPlainString());
            }
            return raw;
        }
    }

    public record WorthSnapshot(Map<String, BigDecimal> prices) {
        public WorthSnapshot {
            Map<String, BigDecimal> clean = new LinkedHashMap<>();
            if (prices != null) {
                for (Map.Entry<String, BigDecimal> entry : prices.entrySet()) {
                    String key = normalizeItemId(entry.getKey());
                    BigDecimal value = entry.getValue();
                    if (!key.isEmpty() && value != null && value.compareTo(BigDecimal.ZERO) > 0) {
                        clean.put(key, value);
                    }
                }
            }
            prices = Collections.unmodifiableMap(clean);
        }

        public static WorthSnapshot defaults() {
            Map<String, BigDecimal> parsed = new LinkedHashMap<>();
            for (Map.Entry<String, String> entry : defaultPrices().entrySet()) {
                parsed.put(entry.getKey(), new BigDecimal(entry.getValue()));
            }
            return new WorthSnapshot(parsed);
        }

        public static WorthSnapshot fromRaw(RawWorth raw) {
            if (raw == null || raw.prices == null) {
                return defaults();
            }
            Map<String, BigDecimal> parsed = new LinkedHashMap<>();
            for (Map.Entry<String, String> entry : raw.prices.entrySet()) {
                String key = normalizeItemId(entry.getKey());
                if (key.isEmpty() || entry.getValue() == null || entry.getValue().isBlank()) {
                    continue;
                }
                try {
                    BigDecimal val = new BigDecimal(entry.getValue().trim());
                    if (val.compareTo(BigDecimal.ZERO) > 0) {
                        parsed.put(key, val);
                    }
                } catch (NumberFormatException ex) {
                    LOGGER.warn("[RareCandyEssentials] Ignoring invalid worth price '{}' for item '{}'.", entry.getValue(), key);
                }
            }
            return new WorthSnapshot(parsed);
        }

        public Optional<BigDecimal> lookup(String rawItemId) {
            String key = normalizeItemId(rawItemId);
            return key.isEmpty() ? Optional.empty() : Optional.ofNullable(prices.get(key));
        }

        public WorthSnapshot withPrice(String rawItemId, BigDecimal price) {
            String key = normalizeItemId(rawItemId);
            Map<String, BigDecimal> copy = new LinkedHashMap<>(prices);
            if (price == null || price.compareTo(BigDecimal.ZERO) <= 0) {
                copy.remove(key);
            } else {
                copy.put(key, price);
            }
            return new WorthSnapshot(copy);
        }

        public static String normalizeItemId(String raw) {
            if (raw == null || raw.isBlank()) {
                return "";
            }
            String lower = raw.trim().toLowerCase(Locale.ROOT);
            return lower.contains(":") ? lower : "minecraft:" + lower;
        }
    }
}
