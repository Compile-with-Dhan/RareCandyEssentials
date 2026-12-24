package com.rarecandy.essentials.discord;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import com.rarecandy.essentials.config.DiscordConfig;
import com.rarecandy.rarecandyapi.scheduler.Scheduler;
import com.rarecandy.rarecandyapi.util.DiscordWebhookHelper;
import org.slf4j.Logger;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

public final class DiscordRestClient {

    public static final String API_BASE = "https://discord.com/api/v10";
    private static final Duration TIMEOUT = Duration.ofSeconds(5);
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new Gson();

    private final HttpClient httpClient;

    public record RestCheckResult(boolean ok, String label, int statusCode, String detail) {
    }

    public record ValidationReport(boolean tokenValid, String botTag, int tokenStatus, List<RestCheckResult> checks) {
    }

    public DiscordRestClient() {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(TIMEOUT)
                .build();
    }

    public void sendChannelMessage(String channelId, String content, boolean sanitizeMentions) {
        DiscordConfig.DiscordSnapshot cfg = DiscordConfig.get();
        if (!cfg.isConnectable() || channelId == null || channelId.isBlank() || content == null || content.isBlank()) {
            return;
        }
        String sanitized = DiscordSanitizer.sanitizeMcToDiscord(content, sanitizeMentions);
        List<String> chunks = DiscordSanitizer.chunkMessage(sanitized, DiscordSanitizer.MAX_DISCORD_MESSAGE_LENGTH);
        for (String chunk : chunks) {
            JsonObject payload = new JsonObject();
            payload.addProperty("content", chunk);
            if (sanitizeMentions) {
                JsonObject allowed = new JsonObject();
                allowed.add("parse", new JsonArray());
                payload.add("allowed_mentions", allowed);
            }
            sendBotRequestAsync("POST", "/channels/" + channelId.trim() + "/messages", cfg.botToken(), GSON.toJson(payload), 0);
        }
    }

    public void sendChannelEmbed(String channelId, String title, String description, int colorRgb) {
        DiscordConfig.DiscordSnapshot cfg = DiscordConfig.get();
        if (!cfg.isConnectable() || channelId == null || channelId.isBlank()) {
            return;
        }
        JsonObject embed = new JsonObject();
        if (title != null && !title.isBlank()) {
            embed.addProperty("title", DiscordSanitizer.truncate(DiscordSanitizer.sanitizeMcToDiscord(title, true), 256));
        }
        if (description != null && !description.isBlank()) {
            embed.addProperty("description", DiscordSanitizer.truncate(DiscordSanitizer.sanitizeMcToDiscord(description, true), 4000));
        }
        embed.addProperty("color", colorRgb & 0xFFFFFF);
        embed.addProperty("timestamp", Instant.now().toString());
        JsonArray embeds = new JsonArray();
        embeds.add(embed);
        JsonObject payload = new JsonObject();
        payload.add("embeds", embeds);
        sendBotRequestAsync("POST", "/channels/" + channelId.trim() + "/messages", cfg.botToken(), GSON.toJson(payload), 0);
    }

    public void sendWebhookMessage(String webhookUrl, String username, String avatarUrl, String content, boolean sanitizeMentions) {
        if (!DiscordWebhookHelper.isValidHttpsUrl(webhookUrl) || content == null || content.isBlank()) {
            return;
        }
        String sanitized = DiscordSanitizer.sanitizeMcToDiscord(content, sanitizeMentions);
        List<String> chunks = DiscordSanitizer.chunkMessage(sanitized, DiscordSanitizer.MAX_DISCORD_MESSAGE_LENGTH);
        for (String chunk : chunks) {
            JsonObject payload = new JsonObject();
            payload.addProperty("content", chunk);
            if (username != null && !username.isBlank()) {
                payload.addProperty("username", DiscordSanitizer.truncate(DiscordSanitizer.sanitizeMcToDiscord(username, true), 80));
            }
            if (avatarUrl != null && !avatarUrl.isBlank() && avatarUrl.startsWith("https://")) {
                payload.addProperty("avatar_url", avatarUrl);
            }
            if (sanitizeMentions) {
                JsonObject allowed = new JsonObject();
                allowed.add("parse", new JsonArray());
                payload.add("allowed_mentions", allowed);
            }
            sendWebhookRequestAsync(webhookUrl, GSON.toJson(payload), 0);
        }
    }

    public void addGuildMemberRole(String guildId, String discordUserId, String roleId) {
        DiscordConfig.DiscordSnapshot cfg = DiscordConfig.get();
        if (!cfg.isConnectable() || isBlank(guildId) || isBlank(discordUserId) || isBlank(roleId)) {
            return;
        }
        String path = "/guilds/" + guildId.trim() + "/members/" + discordUserId.trim() + "/roles/" + roleId.trim();
        sendBotRequestAsync("PUT", path, cfg.botToken(), "", 0);
    }

    public void removeGuildMemberRole(String guildId, String discordUserId, String roleId) {
        DiscordConfig.DiscordSnapshot cfg = DiscordConfig.get();
        if (!cfg.isConnectable() || isBlank(guildId) || isBlank(discordUserId) || isBlank(roleId)) {
            return;
        }
        String path = "/guilds/" + guildId.trim() + "/members/" + discordUserId.trim() + "/roles/" + roleId.trim();
        sendBotRequestAsync("DELETE", path, cfg.botToken(), "", 0);
    }

    public void updateGuildMemberNickname(String guildId, String discordUserId, String nickname) {
        DiscordConfig.DiscordSnapshot cfg = DiscordConfig.get();
        if (!cfg.isConnectable() || isBlank(guildId) || isBlank(discordUserId)) {
            return;
        }
        JsonObject payload = new JsonObject();
        String safeNick = nickname != null ? DiscordSanitizer.truncate(nickname.trim(), 32) : "";
        payload.addProperty("nick", safeNick);
        String path = "/guilds/" + guildId.trim() + "/members/" + discordUserId.trim();
        sendBotRequestAsync("PATCH", path, cfg.botToken(), GSON.toJson(payload), 0);
    }

    public void updateChannelTopic(String channelId, String topic) {
        DiscordConfig.DiscordSnapshot cfg = DiscordConfig.get();
        if (!cfg.isConnectable() || isBlank(channelId)) {
            return;
        }
        JsonObject payload = new JsonObject();
        String safeTopic = topic != null ? DiscordSanitizer.truncate(topic.trim(), 1024) : "";
        payload.addProperty("topic", safeTopic);
        sendBotRequestAsync("PATCH", "/channels/" + channelId.trim(), cfg.botToken(), GSON.toJson(payload), 0);
    }

    public void banGuildMember(String guildId, String discordUserId, String reason) {
        DiscordConfig.DiscordSnapshot cfg = DiscordConfig.get();
        if (!cfg.isConnectable() || isBlank(guildId) || isBlank(discordUserId)) {
            return;
        }
        JsonObject payload = new JsonObject();
        payload.addProperty("delete_message_seconds", 0);
        String path = "/guilds/" + guildId.trim() + "/bans/" + discordUserId.trim();
        sendBotRequestAsync("PUT", path, cfg.botToken(), GSON.toJson(payload), 0);
    }

    public void unbanGuildMember(String guildId, String discordUserId) {
        DiscordConfig.DiscordSnapshot cfg = DiscordConfig.get();
        if (!cfg.isConnectable() || isBlank(guildId) || isBlank(discordUserId)) {
            return;
        }
        String path = "/guilds/" + guildId.trim() + "/bans/" + discordUserId.trim();
        sendBotRequestAsync("DELETE", path, cfg.botToken(), "", 0);
    }

    public List<String> getGuildMemberRoles(String guildId, String discordUserId) {
        DiscordConfig.DiscordSnapshot cfg = DiscordConfig.get();
        if (!cfg.isConnectable() || isBlank(guildId) || isBlank(discordUserId)) {
            return null;
        }
        String path = "/guilds/" + guildId.trim() + "/members/" + discordUserId.trim();
        HttpResponse<String> resp = executeSync("GET", API_BASE + path, cfg.botToken(), null);
        if (resp == null || resp.statusCode() < 200 || resp.statusCode() >= 300 || resp.body() == null || resp.body().isBlank()) {
            return null;
        }
        List<String> roles = new ArrayList<>();
        try {
            JsonObject obj = JsonParser.parseString(resp.body()).getAsJsonObject();
            if (obj.has("roles") && obj.get("roles").isJsonArray()) {
                JsonArray arr = obj.getAsJsonArray("roles");
                for (int i = 0; i < arr.size(); i++) {
                    roles.add(arr.get(i).getAsString());
                }
            }
        } catch (Exception ex) {
            LOGGER.warn("[RareCandyEssentials] Failed parsing member roles for {}: {}", discordUserId, ex.getMessage());
            return null;
        }
        return roles;
    }

    public CompletableFuture<ValidationReport> validateBotTokenAndChannels(DiscordConfig.DiscordSnapshot cfg) {
        return CompletableFuture.supplyAsync(() -> {
            List<RestCheckResult> checks = new ArrayList<>();
            if (cfg == null || !cfg.isTokenConfigured()) {
                checks.add(new RestCheckResult(false, "botToken", 0, "Missing or placeholder token"));
                return new ValidationReport(false, "", 0, checks);
            }
            HttpResponse<String> meResp = executeSync("GET", API_BASE + "/users/@me", cfg.botToken(), null);
            boolean tokenOk = meResp != null && meResp.statusCode() >= 200 && meResp.statusCode() < 300;
            int tokenStatus = meResp != null ? meResp.statusCode() : 0;
            String botTag = "";
            if (tokenOk && meResp.body() != null && !meResp.body().isBlank()) {
                try {
                    JsonObject obj = JsonParser.parseString(meResp.body()).getAsJsonObject();
                    String uname = obj.has("username") ? obj.get("username").getAsString() : "";
                    String discrim = obj.has("discriminator") ? obj.get("discriminator").getAsString() : "0";
                    botTag = "0".equals(discrim) ? uname : uname + "#" + discrim;
                } catch (Exception ex) {
                    LOGGER.warn("[RareCandyEssentials] Failed parsing Discord /users/@me response: {}", ex.getMessage());
                }
            }
            checks.add(new RestCheckResult(tokenOk, "users/@me", tokenStatus,
                    tokenOk ? ("Authenticated as " + botTag) : ("HTTP " + tokenStatus)));

            if (tokenOk) {
                checkChannel(cfg, "chatChannelId", cfg.chatChannelId(), checks);
                checkChannel(cfg, "staffChatChannelId", cfg.staffChatChannelId(), checks);
                checkChannel(cfg, "consoleChannelId", cfg.consoleChannelId(), checks);
                checkChannel(cfg, "moderationChannelId", cfg.moderationChannelId(), checks);
                checkChannel(cfg, "linkChannelId", cfg.linkChannelId(), checks);
            }
            checkWebhook("chatWebhookUrl", cfg.chatWebhookUrl(), checks);
            checkWebhook("moderationWebhookUrl", cfg.moderationWebhookUrl(), checks);
            return new ValidationReport(tokenOk, botTag, tokenStatus, checks);
        });
    }

    private void checkChannel(DiscordConfig.DiscordSnapshot cfg, String label, String channelId, List<RestCheckResult> out) {
        if (isBlank(channelId)) {
            return;
        }
        HttpResponse<String> resp = executeSync("GET", API_BASE + "/channels/" + channelId.trim(), cfg.botToken(), null);
        int status = resp != null ? resp.statusCode() : 0;
        boolean ok = status >= 200 && status < 300;
        out.add(new RestCheckResult(ok, label, status, ok ? "Accessible" : ("HTTP " + status)));
    }

    private void checkWebhook(String label, String url, List<RestCheckResult> out) {
        if (isBlank(url)) {
            return;
        }
        if (!DiscordWebhookHelper.isValidHttpsUrl(url)) {
            out.add(new RestCheckResult(false, label, 0, "Invalid HTTPS URL"));
            return;
        }
        HttpResponse<String> resp = executeSync("GET", url.trim(), null, null);
        int status = resp != null ? resp.statusCode() : 0;
        boolean ok = status >= 200 && status < 300;
        out.add(new RestCheckResult(ok, label, status, ok ? "Valid webhook" : ("HTTP " + status)));
    }

    private void sendBotRequestAsync(String method, String path, String botToken, String jsonBody, int attempt) {
        Scheduler.async(() -> {
            HttpResponse<String> resp = executeSync(method, API_BASE + path, botToken, jsonBody);
            if (resp == null) {
                return;
            }
            int status = resp.statusCode();
            if (status == 429 && attempt < 2) {
                long retryMs = parseRetryAfterMillis(resp.body());
                Executor delayed = CompletableFuture.delayedExecutor(retryMs, TimeUnit.MILLISECONDS);
                CompletableFuture.runAsync(() -> sendBotRequestAsync(method, path, botToken, jsonBody, attempt + 1), delayed);
                return;
            }
            if (status < 200 || status >= 300) {
                LOGGER.warn("[RareCandyEssentials] Discord REST {} {} returned HTTP {}.", method, path, status);
            }
        });
    }

    private void sendWebhookRequestAsync(String webhookUrl, String jsonBody, int attempt) {
        Scheduler.async(() -> {
            HttpResponse<String> resp = executeSync("POST", webhookUrl, null, jsonBody);
            if (resp == null) {
                return;
            }
            int status = resp.statusCode();
            if (status == 429 && attempt < 2) {
                long retryMs = parseRetryAfterMillis(resp.body());
                Executor delayed = CompletableFuture.delayedExecutor(retryMs, TimeUnit.MILLISECONDS);
                CompletableFuture.runAsync(() -> sendWebhookRequestAsync(webhookUrl, jsonBody, attempt + 1), delayed);
                return;
            }
            if (status < 200 || status >= 300) {
                LOGGER.warn("[RareCandyEssentials] Discord webhook POST returned HTTP {}.", status);
            }
        });
    }

    private HttpResponse<String> executeSync(String method, String fullUrl, String botToken, String jsonBody) {
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder()
                    .uri(URI.create(fullUrl))
                    .timeout(TIMEOUT)
                    .header("User-Agent", "RareCandyEssentials/1.2.0-rc.1");
            if (botToken != null && !botToken.isBlank()) {
                builder.header("Authorization", "Bot " + botToken.trim());
            }
            if ("POST".equals(method)) {
                builder.header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(jsonBody != null ? jsonBody : "{}"));
            } else if ("PATCH".equals(method)) {
                builder.header("Content-Type", "application/json")
                        .method("PATCH", HttpRequest.BodyPublishers.ofString(jsonBody != null ? jsonBody : "{}"));
            } else if ("PUT".equals(method)) {
                if (jsonBody != null && !jsonBody.isBlank()) {
                    builder.header("Content-Type", "application/json")
                            .PUT(HttpRequest.BodyPublishers.ofString(jsonBody));
                } else {
                    builder.header("Content-Length", "0")
                            .PUT(HttpRequest.BodyPublishers.noBody());
                }
            } else if ("DELETE".equals(method)) {
                builder.DELETE();
            } else {
                builder.GET();
            }
            return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        } catch (Exception ex) {
            LOGGER.warn("[RareCandyEssentials] Discord REST request failed ({} {}): {}",
                    method, DiscordSanitizer.redactSecrets(fullUrl, botToken), ex.getMessage());
            return null;
        }
    }

    static long parseRetryAfterMillis(String body) {
        if (body == null || body.isBlank()) {
            return 1500L;
        }
        try {
            JsonObject obj = JsonParser.parseString(body).getAsJsonObject();
            if (obj.has("retry_after")) {
                double seconds = obj.get("retry_after").getAsDouble();
                if (Double.isFinite(seconds) && seconds > 0.0) {
                    return Math.min(15_000L, Math.max(250L, (long) Math.ceil(seconds * 1000.0)));
                }
            }
        } catch (Exception ex) {
            LOGGER.debug("[RareCandyEssentials] Failed parsing retry_after payload: {}", ex.getMessage());
        }
        return 1500L;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
