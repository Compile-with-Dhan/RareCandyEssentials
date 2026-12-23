package com.rarecandy.essentials.migration;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.logging.LogUtils;
import com.rarecandy.essentials.service.HomeService;
import com.rarecandy.essentials.service.WarpService;
import com.rarecandy.essentials.storage.EssentialsDatabase;
import com.rarecandy.essentials.storage.StoredLocation;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

public final class FtbEssentialsImporter {

    private static final Logger LOGGER = LogUtils.getLogger();

    public record ParsedPlayerData(
            UUID uuid,
            String nickname,
            boolean godMode,
            boolean flyEnabled,
            Map<String, StoredLocation> homes,
            int skippedInvalidHomes
    ) {
    }

    public record ImportReport(
            int filesScanned,
            int playersFound,
            int homesFound,
            int homesImported,
            int warpsFound,
            int warpsImported,
            int nicknamesFound,
            int nicknamesImported,
            int conflicts,
            int skippedInvalid,
            int malformedFiles,
            boolean applied
    ) {
    }

    private FtbEssentialsImporter() {
    }

    public static Path resolveFtbDir(Path worldOrCustomDir) {
        if (worldOrCustomDir == null) {
            return null;
        }
        if (Files.isDirectory(worldOrCustomDir.resolve("playerdata")) || Files.exists(worldOrCustomDir.resolve("warps.snbt"))) {
            return worldOrCustomDir;
        }
        Path direct = worldOrCustomDir.resolve("ftbessentials");
        if (Files.isDirectory(direct)) {
            return direct;
        }
        Path dataSub = worldOrCustomDir.resolve("data").resolve("ftbessentials");
        if (Files.isDirectory(dataSub)) {
            return dataSub;
        }
        return direct;
    }

    public static ImportReport runImport(Path worldOrCustomDir, boolean apply, boolean overwrite) {
        Path ftbDir = resolveFtbDir(worldOrCustomDir);
        if (ftbDir == null || !Files.isDirectory(ftbDir)) {
            return new ImportReport(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, apply);
        }

        int filesScanned = 0;
        int malformedFiles = 0;
        int skippedInvalid = 0;
        int warpsFound = 0;
        int warpsImported = 0;
        int playersFound = 0;
        int homesFound = 0;
        int homesImported = 0;
        int nicknamesFound = 0;
        int nicknamesImported = 0;
        int conflicts = 0;
        long now = System.currentTimeMillis();

        Map<String, StoredLocation> existingWarps = EssentialsDatabase.loadAllWarpsSync();

        Path warpsFile = ftbDir.resolve("warps.snbt");
        if (Files.isRegularFile(warpsFile)) {
            filesScanned++;
            try {
                String content = Files.readString(warpsFile, StandardCharsets.UTF_8);
                CompoundTag root = TagParser.parseTag(content);
                CompoundTag warpsTag = root.contains("warps", Tag.TAG_COMPOUND) ? root.getCompound("warps") : root;
                for (String rawName : warpsTag.getAllKeys()) {
                    if (!warpsTag.contains(rawName, Tag.TAG_COMPOUND)) {
                        continue;
                    }
                    String normalized = WarpService.normalizeName(rawName);
                    if (!WarpService.isValidName(normalized)) {
                        skippedInvalid++;
                        continue;
                    }
                    Optional<StoredLocation> locOpt = parseLocation(warpsTag.getCompound(rawName));
                    if (locOpt.isEmpty()) {
                        skippedInvalid++;
                        continue;
                    }
                    warpsFound++;
                    boolean exists = existingWarps.containsKey(normalized);
                    if (exists && !overwrite) {
                        conflicts++;
                        continue;
                    }
                    if (exists) {
                        conflicts++;
                    }
                    if (apply) {
                        EssentialsDatabase.saveWarpSync(normalized, locOpt.get(), "ftb-import", now);
                        WarpService.putLocal(normalized, locOpt.get());
                        warpsImported++;
                    }
                }
            } catch (IOException | CommandSyntaxException ex) {
                malformedFiles++;
                LOGGER.warn("[RareCandyEssentials] Failed to parse FTB warps file '{}': {}", warpsFile, ex.getMessage());
            }
        }

        Path playerDataDir = ftbDir.resolve("playerdata");
        if (Files.isDirectory(playerDataDir)) {
            List<Path> snbtFiles = new ArrayList<>();
            try (Stream<Path> stream = Files.list(playerDataDir)) {
                stream.filter(p -> Files.isRegularFile(p) && p.getFileName().toString().endsWith(".snbt"))
                        .forEach(snbtFiles::add);
            } catch (IOException ex) {
                LOGGER.warn("[RareCandyEssentials] Failed to list FTB playerdata directory '{}': {}", playerDataDir, ex.getMessage());
            }

            for (Path file : snbtFiles) {
                filesScanned++;
                String fileName = file.getFileName().toString();
                String uuidPart = fileName.substring(0, fileName.length() - 5);
                UUID uuid;
                try {
                    uuid = UUID.fromString(uuidPart);
                } catch (IllegalArgumentException ex) {
                    malformedFiles++;
                    LOGGER.warn("[RareCandyEssentials] Skipping non-UUID FTB file '{}'.", fileName);
                    continue;
                }

                try {
                    String content = Files.readString(file, StandardCharsets.UTF_8);
                    ParsedPlayerData parsed = parsePlayerSnbt(uuid, content);
                    playersFound++;
                    skippedInvalid += parsed.skippedInvalidHomes();

                    if (!parsed.homes().isEmpty()) {
                        Map<String, StoredLocation> existingHomes = EssentialsDatabase.loadHomesForUserSync(uuid);
                        for (Map.Entry<String, StoredLocation> entry : parsed.homes().entrySet()) {
                            homesFound++;
                            boolean exists = existingHomes.containsKey(entry.getKey());
                            if (exists) {
                                conflicts++;
                                if (!overwrite) {
                                    continue;
                                }
                            }
                            if (apply) {
                                EssentialsDatabase.saveHomeSync(uuid, entry.getKey(), entry.getValue(), now);
                                homesImported++;
                            }
                        }
                    }

                    if (parsed.nickname() != null && !parsed.nickname().isBlank()) {
                        nicknamesFound++;
                        Optional<EssentialsDatabase.SocialProfile> existingProfile = EssentialsDatabase.loadSocialProfileSync(uuid);
                        boolean hasNick = existingProfile.isPresent()
                                && existingProfile.get().nickname() != null
                                && !existingProfile.get().nickname().isBlank();
                        if (hasNick) {
                            conflicts++;
                        }
                        if (apply && (!hasNick || overwrite)) {
                            boolean msgToggle = existingProfile.map(EssentialsDatabase.SocialProfile::msgToggle).orElse(false);
                            boolean socialSpy = existingProfile.map(EssentialsDatabase.SocialProfile::socialSpy).orElse(false);
                            EssentialsDatabase.saveSocialProfileSync(new EssentialsDatabase.SocialProfile(
                                    uuid, parsed.nickname(), msgToggle, socialSpy, now
                            ));
                            nicknamesImported++;
                        }
                    }
                } catch (IOException | CommandSyntaxException ex) {
                    malformedFiles++;
                    LOGGER.warn("[RareCandyEssentials] Skipping malformed FTB file '{}': {}", fileName, ex.getMessage());
                }
            }
        }

        return new ImportReport(
                filesScanned, playersFound, homesFound, homesImported,
                warpsFound, warpsImported, nicknamesFound, nicknamesImported,
                conflicts, skippedInvalid, malformedFiles, apply
        );
    }

    public static ParsedPlayerData parsePlayerSnbt(UUID uuid, String snbt) throws CommandSyntaxException {
        CompoundTag root = TagParser.parseTag(snbt);
        String nick = root.contains("nick", Tag.TAG_STRING) ? root.getString("nick") : null;
        if (nick != null && nick.isBlank()) {
            nick = null;
        }
        boolean god = root.contains("god_mode") && root.getBoolean("god_mode");
        boolean fly = root.contains("fly") && root.getBoolean("fly");
        Map<String, StoredLocation> homes = new LinkedHashMap<>();
        int skipped = 0;
        if (root.contains("homes", Tag.TAG_COMPOUND)) {
            CompoundTag homesTag = root.getCompound("homes");
            for (String rawName : homesTag.getAllKeys()) {
                if (!homesTag.contains(rawName, Tag.TAG_COMPOUND)) {
                    skipped++;
                    continue;
                }
                String normalized = HomeService.normalizeName(rawName);
                if (!HomeService.isValidName(normalized)) {
                    skipped++;
                    continue;
                }
                Optional<StoredLocation> locOpt = parseLocation(homesTag.getCompound(rawName));
                if (locOpt.isPresent()) {
                    homes.put(normalized, locOpt.get());
                } else {
                    skipped++;
                }
            }
        }
        return new ParsedPlayerData(uuid, nick, god, fly, homes, skipped);
    }

    public static Optional<StoredLocation> parseLocation(CompoundTag tag) {
        if (tag == null || !tag.contains("dim", Tag.TAG_STRING)) {
            return Optional.empty();
        }
        String dim = tag.getString("dim");
        double x;
        double y;
        double z;
        if (tag.contains("pos", Tag.TAG_INT_ARRAY) && tag.getIntArray("pos").length >= 3) {
            int[] arr = tag.getIntArray("pos");
            x = arr[0] + 0.5;
            y = arr[1];
            z = arr[2] + 0.5;
        } else if (tag.contains("x") && tag.contains("y") && tag.contains("z")) {
            x = tag.getDouble("x");
            y = tag.getDouble("y");
            z = tag.getDouble("z");
        } else {
            return Optional.empty();
        }
        float yaw = tag.contains("yaw") ? tag.getFloat("yaw") : (tag.contains("yRot") ? tag.getFloat("yRot") : 0.0f);
        float pitch = tag.contains("pitch") ? tag.getFloat("pitch") : (tag.contains("xRot") ? tag.getFloat("xRot") : 0.0f);
        StoredLocation loc = new StoredLocation(dim, x, y, z, yaw, pitch);
        return loc.isValid() ? Optional.of(loc) : Optional.empty();
    }
}
