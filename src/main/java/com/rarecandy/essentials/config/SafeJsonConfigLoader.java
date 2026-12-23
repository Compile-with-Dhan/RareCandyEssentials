package com.rarecandy.essentials.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.logging.LogUtils;
import com.rarecandy.rarecandyapi.config.JsonConfigHelper;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Objects;
import java.util.function.Supplier;

final class SafeJsonConfigLoader {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .disableHtmlEscaping()
            .create();

    private SafeJsonConfigLoader() {
    }

    static <T> T loadOrCreate(Path file, Class<T> type, Supplier<T> defaultSupplier) {
        Objects.requireNonNull(file, "file must not be null");
        Objects.requireNonNull(type, "type must not be null");
        Objects.requireNonNull(defaultSupplier, "defaultSupplier must not be null");

        if (Files.exists(file)) {
            try {
                String raw = Files.readString(file, StandardCharsets.UTF_8);
                if (!raw.isBlank()) {
                    T loaded = GSON.fromJson(raw, type);
                    if (loaded != null) {
                        return loaded;
                    }
                }
                LOGGER.warn("[RareCandyEssentials] Config file '{}' was empty or null; backing up and regenerating defaults.", file);
                backupCorruptFile(file);
            } catch (Exception ex) {
                LOGGER.error("[RareCandyEssentials] Failed to parse config file '{}': {}. Backing up and regenerating defaults.", file, ex.getMessage());
                backupCorruptFile(file);
            }
        }

        T defaults = defaultSupplier.get();
        JsonConfigHelper.save(file, defaults);
        return defaults;
    }

    static <T> boolean save(Path file, T config) {
        return JsonConfigHelper.save(file, config);
    }

    static Path backupCorruptFile(Path file) {
        if (file == null || !Files.exists(file)) {
            return null;
        }
        String fileName = file.getFileName().toString();
        String baseName = fileName;
        String extension = "";
        int dotIndex = fileName.lastIndexOf('.');
        if (dotIndex > 0) {
            baseName = fileName.substring(0, dotIndex);
            extension = fileName.substring(dotIndex);
        }
        String backupName = baseName + "-corrupt-" + System.currentTimeMillis() + extension;
        Path backupPath = file.resolveSibling(backupName);
        try {
            return Files.move(file, backupPath, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            LOGGER.warn("[RareCandyEssentials] Failed to back up corrupt config file '{}': {}", file, ex.getMessage());
            return null;
        }
    }
}
