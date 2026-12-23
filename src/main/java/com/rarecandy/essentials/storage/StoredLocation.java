package com.rarecandy.essentials.storage;

import java.util.Locale;

public record StoredLocation(
        String worldId,
        double x,
        double y,
        double z,
        float yaw,
        float pitch
) {
    public boolean isValid() {
        return worldId != null
                && !worldId.isBlank()
                && Double.isFinite(x)
                && Double.isFinite(y)
                && Double.isFinite(z)
                && Float.isFinite(yaw)
                && Float.isFinite(pitch);
    }

    public String formatX() {
        return String.format(Locale.ROOT, "%.2f", x);
    }

    public String formatY() {
        return String.format(Locale.ROOT, "%.2f", y);
    }

    public String formatZ() {
        return String.format(Locale.ROOT, "%.2f", z);
    }

    public String serializeCompact() {
        return worldId + ";" + x + ";" + y + ";" + z + ";" + yaw + ";" + pitch;
    }

    public static StoredLocation parseCompact(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String[] parts = raw.split(";");
        if (parts.length != 6) {
            return null;
        }
        try {
            StoredLocation location = new StoredLocation(
                    parts[0].trim(),
                    Double.parseDouble(parts[1].trim()),
                    Double.parseDouble(parts[2].trim()),
                    Double.parseDouble(parts[3].trim()),
                    Float.parseFloat(parts[4].trim()),
                    Float.parseFloat(parts[5].trim())
            );
            return location.isValid() ? location : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
