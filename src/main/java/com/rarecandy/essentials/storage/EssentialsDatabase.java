package com.rarecandy.essentials.storage;

import com.mojang.logging.LogUtils;
import com.rarecandy.rarecandyapi.database.DatabaseManager;
import org.slf4j.Logger;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;

public final class EssentialsDatabase {

    private static final Logger LOGGER = LogUtils.getLogger();
    public static final String MOD_ID = "rarecandyessentials";
    public static final String USERS_TABLE = "rce_users";
    public static final String SPAWNS_TABLE = "rce_spawns";

    private static final AtomicBoolean MIGRATIONS_REGISTERED = new AtomicBoolean(false);
    private static final AtomicBoolean INITIALIZED = new AtomicBoolean(false);

    private static final String DDL_USERS = "CREATE TABLE IF NOT EXISTS " + USERS_TABLE + " ("
            + "uuid VARCHAR(36) PRIMARY KEY, "
            + "username VARCHAR(32) NOT NULL, "
            + "first_join_ms BIGINT NOT NULL, "
            + "last_join_ms BIGINT NOT NULL, "
            + "last_quit_ms BIGINT NOT NULL, "
            + "playtime_ms BIGINT NOT NULL, "
            + "last_world VARCHAR(128), "
            + "last_x DOUBLE NOT NULL DEFAULT 0, "
            + "last_y DOUBLE NOT NULL DEFAULT 0, "
            + "last_z DOUBLE NOT NULL DEFAULT 0, "
            + "last_yaw FLOAT NOT NULL DEFAULT 0, "
            + "last_pitch FLOAT NOT NULL DEFAULT 0, "
            + "logout_world VARCHAR(128), "
            + "logout_x DOUBLE NOT NULL DEFAULT 0, "
            + "logout_y DOUBLE NOT NULL DEFAULT 0, "
            + "logout_z DOUBLE NOT NULL DEFAULT 0, "
            + "logout_yaw FLOAT NOT NULL DEFAULT 0, "
            + "logout_pitch FLOAT NOT NULL DEFAULT 0, "
            + "nickname VARCHAR(128), "
            + "afk_flag INT NOT NULL DEFAULT 0, "
            + "vanished_flag INT NOT NULL DEFAULT 0, "
            + "muted_until_ms BIGINT NOT NULL DEFAULT 0, "
            + "metadata_json TEXT"
            + ");";

    private static final String DDL_SPAWNS = "CREATE TABLE IF NOT EXISTS " + SPAWNS_TABLE + " ("
            + "spawn_group VARCHAR(64) PRIMARY KEY, "
            + "world_id VARCHAR(128) NOT NULL, "
            + "x DOUBLE NOT NULL, "
            + "y DOUBLE NOT NULL, "
            + "z DOUBLE NOT NULL, "
            + "yaw FLOAT NOT NULL, "
            + "pitch FLOAT NOT NULL, "
            + "updated_by VARCHAR(64) NOT NULL, "
            + "updated_at_ms BIGINT NOT NULL"
            + ");";

    private EssentialsDatabase() {
    }

    public enum LoadStatus {
        FOUND,
        NOT_FOUND,
        DB_ERROR
    }

    public record UserLoadResult(LoadStatus status, UserData userData) {
    }

    public static boolean init() {
        if (!DatabaseManager.isAvailable()) {
            LOGGER.warn("[RareCandyEssentials] RareCandyAPI DatabaseManager unavailable; running without persistent DB.");
            return false;
        }
        if (MIGRATIONS_REGISTERED.compareAndSet(false, true)) {
            DatabaseManager.registerMigration(MOD_ID, 1, "create_rce_users", DDL_USERS);
            DatabaseManager.registerMigration(MOD_ID, 2, "create_rce_spawns", DDL_SPAWNS);
        }
        try {
            boolean applied = DatabaseManager.applyMigrations(MOD_ID);
            INITIALIZED.set(applied);
            if (!applied) {
                LOGGER.error("[RareCandyEssentials] Failed to apply database migrations.");
            }
            return applied;
        } catch (Exception ex) {
            INITIALIZED.set(false);
            LOGGER.error("[RareCandyEssentials] Error during database initialization: {}", ex.getMessage(), ex);
            return false;
        }
    }

    public static void resetState() {
        INITIALIZED.set(false);
    }

    public static boolean isInitialized() {
        return INITIALIZED.get() && DatabaseManager.isAvailable();
    }

    public static String getBackendName() {
        if (!DatabaseManager.isAvailable()) {
            return "Offline";
        }
        return DatabaseManager.isSQLite() ? "SQLite" : "MySQL";
    }

    public static CompletableFuture<UserLoadResult> loadUserAsync(UUID uuid) {
        return DatabaseManager.supplyAsyncDbTask(
                () -> loadUserSync(uuid),
                new UserLoadResult(LoadStatus.DB_ERROR, null)
        );
    }

    public static UserLoadResult loadUserSync(UUID uuid) {
        if (uuid == null) {
            return new UserLoadResult(LoadStatus.DB_ERROR, null);
        }
        if (!DatabaseManager.isAvailable()) {
            return new UserLoadResult(LoadStatus.DB_ERROR, null);
        }
        String sql = "SELECT username, first_join_ms, last_join_ms, last_quit_ms, playtime_ms, "
                + "last_world, last_x, last_y, last_z, last_yaw, last_pitch, "
                + "logout_world, logout_x, logout_y, logout_z, logout_yaw, logout_pitch, "
                + "nickname, afk_flag, vanished_flag, muted_until_ms, metadata_json "
                + "FROM " + USERS_TABLE + " WHERE uuid = ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, uuid.toString());
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) {
                    return new UserLoadResult(LoadStatus.NOT_FOUND, null);
                }
                long firstJoin = rs.getLong("first_join_ms");
                String username = rs.getString("username");
                UserData data = new UserData(uuid, username, firstJoin);
                data.setLastJoinMs(rs.getLong("last_join_ms"));
                data.setLastQuitMs(rs.getLong("last_quit_ms"));
                data.setPlaytimeMs(rs.getLong("playtime_ms"));

                String lastWorld = rs.getString("last_world");
                if (lastWorld != null && !lastWorld.isBlank()) {
                    data.setLastLocation(new StoredLocation(
                            lastWorld,
                            rs.getDouble("last_x"),
                            rs.getDouble("last_y"),
                            rs.getDouble("last_z"),
                            rs.getFloat("last_yaw"),
                            rs.getFloat("last_pitch")
                    ));
                }

                String logoutWorld = rs.getString("logout_world");
                if (logoutWorld != null && !logoutWorld.isBlank()) {
                    data.setLogoutLocation(new StoredLocation(
                            logoutWorld,
                            rs.getDouble("logout_x"),
                            rs.getDouble("logout_y"),
                            rs.getDouble("logout_z"),
                            rs.getFloat("logout_yaw"),
                            rs.getFloat("logout_pitch")
                    ));
                }

                data.setNickname(rs.getString("nickname"));
                data.setAfk(rs.getInt("afk_flag") != 0);
                data.setVanished(rs.getInt("vanished_flag") != 0);
                data.setMutedUntilMs(rs.getLong("muted_until_ms"));
                data.setMetadataJson(rs.getString("metadata_json"));
                data.clearDirty();
                return new UserLoadResult(LoadStatus.FOUND, data);
            }
        } catch (SQLException ex) {
            LOGGER.error("[RareCandyEssentials] Failed to load user {}: {}", uuid, ex.getMessage());
            return new UserLoadResult(LoadStatus.DB_ERROR, null);
        }
    }

    public static CompletableFuture<Void> saveUserAsync(UserData data) {
        if (data == null) {
            return CompletableFuture.completedFuture(null);
        }
        UserData snapshot = data.copySnapshot();
        return DatabaseManager.runAsyncDbTask(() -> saveUserSync(snapshot));
    }

    public static boolean saveUserSync(UserData data) {
        if (data == null || !DatabaseManager.isAvailable()) {
            return false;
        }
        String sql = DatabaseManager.isSQLite() ? buildSqliteUserUpsert() : buildMysqlUserUpsert();
        StoredLocation last = data.getLastLocation();
        StoredLocation logout = data.getLogoutLocation();

        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, data.getUuid().toString());
            stmt.setString(2, truncate(data.getUsername(), 32));
            stmt.setLong(3, data.getFirstJoinMs());
            stmt.setLong(4, data.getLastJoinMs());
            stmt.setLong(5, data.getLastQuitMs());
            stmt.setLong(6, data.getPlaytimeMs());
            bindLocation(stmt, 7, last);
            bindLocation(stmt, 13, logout);
            stmt.setString(19, truncateNullable(data.getNickname(), 128));
            stmt.setInt(20, data.isAfk() ? 1 : 0);
            stmt.setInt(21, data.isVanished() ? 1 : 0);
            stmt.setLong(22, data.getMutedUntilMs());
            stmt.setString(23, data.getMetadataJson());
            stmt.executeUpdate();
            return true;
        } catch (SQLException ex) {
            LOGGER.error("[RareCandyEssentials] Failed to save user {}: {}", data.getUuid(), ex.getMessage());
            return false;
        }
    }

    public static CompletableFuture<Void> saveSpawnAsync(String group, StoredLocation location, String updatedBy, long updatedAtMs) {
        return DatabaseManager.runAsyncDbTask(() -> saveSpawnSync(group, location, updatedBy, updatedAtMs));
    }

    public static boolean saveSpawnSync(String group, StoredLocation location, String updatedBy, long updatedAtMs) {
        if (group == null || group.isBlank() || location == null || !location.isValid()) {
            return false;
        }
        if (!DatabaseManager.isAvailable()) {
            return false;
        }
        String normalizedGroup = group.trim().toLowerCase(Locale.ROOT);
        String sql = DatabaseManager.isSQLite() ? buildSqliteSpawnUpsert() : buildMysqlSpawnUpsert();
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, truncate(normalizedGroup, 64));
            stmt.setString(2, truncate(location.worldId(), 128));
            stmt.setDouble(3, location.x());
            stmt.setDouble(4, location.y());
            stmt.setDouble(5, location.z());
            stmt.setFloat(6, location.yaw());
            stmt.setFloat(7, location.pitch());
            stmt.setString(8, truncate(updatedBy != null ? updatedBy : "Console", 64));
            stmt.setLong(9, updatedAtMs);
            stmt.executeUpdate();
            return true;
        } catch (SQLException ex) {
            LOGGER.error("[RareCandyEssentials] Failed to save spawn '{}': {}", normalizedGroup, ex.getMessage());
            return false;
        }
    }

    public static Map<String, StoredLocation> loadAllSpawnsSync() {
        Map<String, StoredLocation> result = new LinkedHashMap<>();
        if (!DatabaseManager.isAvailable()) {
            return result;
        }
        String sql = "SELECT spawn_group, world_id, x, y, z, yaw, pitch FROM " + SPAWNS_TABLE;
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                String group = rs.getString("spawn_group");
                String worldId = rs.getString("world_id");
                StoredLocation location = new StoredLocation(
                        worldId,
                        rs.getDouble("x"),
                        rs.getDouble("y"),
                        rs.getDouble("z"),
                        rs.getFloat("yaw"),
                        rs.getFloat("pitch")
                );
                if (group != null && !group.isBlank() && location.isValid()) {
                    result.put(group.trim().toLowerCase(Locale.ROOT), location);
                }
            }
        } catch (SQLException ex) {
            LOGGER.error("[RareCandyEssentials] Failed to load spawns from database: {}", ex.getMessage());
        }
        return result;
    }

    private static String buildSqliteUserUpsert() {
        return "INSERT INTO " + USERS_TABLE + " ("
                + "uuid, username, first_join_ms, last_join_ms, last_quit_ms, playtime_ms, "
                + "last_world, last_x, last_y, last_z, last_yaw, last_pitch, "
                + "logout_world, logout_x, logout_y, logout_z, logout_yaw, logout_pitch, "
                + "nickname, afk_flag, vanished_flag, muted_until_ms, metadata_json"
                + ") VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?) "
                + "ON CONFLICT(uuid) DO UPDATE SET "
                + "username=excluded.username, "
                + "first_join_ms=excluded.first_join_ms, "
                + "last_join_ms=excluded.last_join_ms, "
                + "last_quit_ms=excluded.last_quit_ms, "
                + "playtime_ms=excluded.playtime_ms, "
                + "last_world=excluded.last_world, last_x=excluded.last_x, last_y=excluded.last_y, "
                + "last_z=excluded.last_z, last_yaw=excluded.last_yaw, last_pitch=excluded.last_pitch, "
                + "logout_world=excluded.logout_world, logout_x=excluded.logout_x, logout_y=excluded.logout_y, "
                + "logout_z=excluded.logout_z, logout_yaw=excluded.logout_yaw, logout_pitch=excluded.logout_pitch, "
                + "nickname=excluded.nickname, afk_flag=excluded.afk_flag, "
                + "vanished_flag=excluded.vanished_flag, muted_until_ms=excluded.muted_until_ms, "
                + "metadata_json=excluded.metadata_json";
    }

    private static String buildMysqlUserUpsert() {
        return "INSERT INTO " + USERS_TABLE + " ("
                + "uuid, username, first_join_ms, last_join_ms, last_quit_ms, playtime_ms, "
                + "last_world, last_x, last_y, last_z, last_yaw, last_pitch, "
                + "logout_world, logout_x, logout_y, logout_z, logout_yaw, logout_pitch, "
                + "nickname, afk_flag, vanished_flag, muted_until_ms, metadata_json"
                + ") VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?) "
                + "ON DUPLICATE KEY UPDATE "
                + "username=VALUES(username), "
                + "first_join_ms=VALUES(first_join_ms), "
                + "last_join_ms=VALUES(last_join_ms), "
                + "last_quit_ms=VALUES(last_quit_ms), "
                + "playtime_ms=VALUES(playtime_ms), "
                + "last_world=VALUES(last_world), last_x=VALUES(last_x), last_y=VALUES(last_y), "
                + "last_z=VALUES(last_z), last_yaw=VALUES(last_yaw), last_pitch=VALUES(last_pitch), "
                + "logout_world=VALUES(logout_world), logout_x=VALUES(logout_x), logout_y=VALUES(logout_y), "
                + "logout_z=VALUES(logout_z), logout_yaw=VALUES(logout_yaw), logout_pitch=VALUES(logout_pitch), "
                + "nickname=VALUES(nickname), afk_flag=VALUES(afk_flag), "
                + "vanished_flag=VALUES(vanished_flag), muted_until_ms=VALUES(muted_until_ms), "
                + "metadata_json=VALUES(metadata_json)";
    }

    private static String buildSqliteSpawnUpsert() {
        return "INSERT INTO " + SPAWNS_TABLE + " ("
                + "spawn_group, world_id, x, y, z, yaw, pitch, updated_by, updated_at_ms"
                + ") VALUES (?,?,?,?,?,?,?,?,?) "
                + "ON CONFLICT(spawn_group) DO UPDATE SET "
                + "world_id=excluded.world_id, x=excluded.x, y=excluded.y, z=excluded.z, "
                + "yaw=excluded.yaw, pitch=excluded.pitch, updated_by=excluded.updated_by, "
                + "updated_at_ms=excluded.updated_at_ms";
    }

    private static String buildMysqlSpawnUpsert() {
        return "INSERT INTO " + SPAWNS_TABLE + " ("
                + "spawn_group, world_id, x, y, z, yaw, pitch, updated_by, updated_at_ms"
                + ") VALUES (?,?,?,?,?,?,?,?,?) "
                + "ON DUPLICATE KEY UPDATE "
                + "world_id=VALUES(world_id), x=VALUES(x), y=VALUES(y), z=VALUES(z), "
                + "yaw=VALUES(yaw), pitch=VALUES(pitch), updated_by=VALUES(updated_by), "
                + "updated_at_ms=VALUES(updated_at_ms)";
    }

    private static void bindLocation(PreparedStatement stmt, int startIndex, StoredLocation loc) throws SQLException {
        if (loc == null || !loc.isValid()) {
            stmt.setString(startIndex, null);
            stmt.setDouble(startIndex + 1, 0.0);
            stmt.setDouble(startIndex + 2, 0.0);
            stmt.setDouble(startIndex + 3, 0.0);
            stmt.setFloat(startIndex + 4, 0.0f);
            stmt.setFloat(startIndex + 5, 0.0f);
            return;
        }
        stmt.setString(startIndex, truncate(loc.worldId(), 128));
        stmt.setDouble(startIndex + 1, loc.x());
        stmt.setDouble(startIndex + 2, loc.y());
        stmt.setDouble(startIndex + 3, loc.z());
        stmt.setFloat(startIndex + 4, loc.yaw());
        stmt.setFloat(startIndex + 5, loc.pitch());
    }

    private static String truncate(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }

    private static String truncateNullable(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}
