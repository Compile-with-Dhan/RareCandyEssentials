package com.rarecandy.essentials.discord;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

public final class DiscordGatewayClient implements WebSocket.Listener {

    public static final String DEFAULT_GATEWAY_URL = "wss://gateway.discord.gg/?v=10&encoding=json";
    public static final int GATEWAY_INTENTS = (1 << 0) | (1 << 9) | (1 << 15);
    private static final int MAX_BACKOFF_SECONDS = 60;
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new Gson();

    public record InboundMessage(
            String channelId,
            String guildId,
            String authorId,
            String authorName,
            String content,
            List<String> roleIds
    ) {
    }

    public interface MessageHandler {
        void onReady(String botUserId, String botTag);

        void onMessageCreate(InboundMessage message);
    }

    private final HttpClient httpClient;
    private final MessageHandler handler;
    private final ScheduledExecutorService scheduler;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicBoolean heartbeatAcked = new AtomicBoolean(true);
    private final AtomicInteger backoffSeconds = new AtomicInteger(2);
    private final AtomicInteger lastCloseCode = new AtomicInteger(0);
    private final AtomicReference<String> stateLabel = new AtomicReference<>("STOPPED");
    private final AtomicReference<String> lastDiagnostic = new AtomicReference<>("Not started");
    private final AtomicReference<WebSocket> socketRef = new AtomicReference<>(null);
    private final AtomicReference<ScheduledFuture<?>> heartbeatTaskRef = new AtomicReference<>(null);
    private final AtomicReference<ScheduledFuture<?>> reconnectTaskRef = new AtomicReference<>(null);

    private volatile String botToken = "";
    private volatile String botUserId = "";
    private volatile String sessionId = null;
    private volatile String resumeGatewayUrl = null;
    private volatile Integer lastSequence = null;
    private final StringBuilder frameBuffer = new StringBuilder();

    public DiscordGatewayClient(MessageHandler handler) {
        this.handler = handler;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        this.scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "rce-discord-gateway");
            t.setDaemon(true);
            return t;
        });
    }

    public void start(String token) {
        if (token == null || token.isBlank()) {
            stateLabel.set("DISABLED");
            lastDiagnostic.set("No bot token configured");
            return;
        }
        this.botToken = token.trim();
        this.sessionId = null;
        this.resumeGatewayUrl = null;
        this.lastSequence = null;
        this.backoffSeconds.set(2);
        this.lastCloseCode.set(0);
        if (running.compareAndSet(false, true)) {
            connect(DEFAULT_GATEWAY_URL);
        } else {
            cancelScheduled(reconnectTaskRef);
            closeSocketQuietly(1000, "Reconnect requested");
            connect(DEFAULT_GATEWAY_URL);
        }
    }

    public void stop() {
        running.set(false);
        stateLabel.set("STOPPED");
        cancelScheduled(heartbeatTaskRef);
        cancelScheduled(reconnectTaskRef);
        closeSocketQuietly(1000, "Server stopping");
        sessionId = null;
        resumeGatewayUrl = null;
        lastSequence = null;
    }

    public void shutdown() {
        stop();
        scheduler.shutdownNow();
    }

    public void updatePresence(String activityName) {
        WebSocket ws = socketRef.get();
        if (ws == null || !running.get() || activityName == null || activityName.isBlank()) {
            return;
        }
        JsonObject activity = new JsonObject();
        activity.addProperty("name", DiscordSanitizer.truncate(activityName, 128));
        activity.addProperty("type", 0);
        JsonArray activities = new JsonArray();
        activities.add(activity);

        JsonObject d = new JsonObject();
        d.add("since", com.google.gson.JsonNull.INSTANCE);
        d.add("activities", activities);
        d.addProperty("status", "online");
        d.addProperty("afk", false);

        JsonObject packet = new JsonObject();
        packet.addProperty("op", 3);
        packet.add("d", d);
        sendJson(ws, packet);
    }

    public String getState() {
        return stateLabel.get();
    }

    public int getLastCloseCode() {
        return lastCloseCode.get();
    }

    public String getLastDiagnostic() {
        return lastDiagnostic.get();
    }

    public boolean isConnected() {
        return "CONNECTED".equals(stateLabel.get()) || "READY".equals(stateLabel.get());
    }

    private void connect(String url) {
        if (!running.get()) {
            return;
        }
        stateLabel.set("CONNECTING");
        lastDiagnostic.set("Connecting to Discord Gateway");
        String targetUrl = (url == null || url.isBlank()) ? DEFAULT_GATEWAY_URL : url;
        if (!targetUrl.contains("v=10")) {
            targetUrl = targetUrl.endsWith("/") ? targetUrl + "?v=10&encoding=json" : targetUrl + "/?v=10&encoding=json";
        }
        try {
            httpClient.newWebSocketBuilder()
                    .connectTimeout(Duration.ofSeconds(10))
                    .buildAsync(URI.create(targetUrl), this)
                    .whenComplete((ws, error) -> {
                        if (error != null) {
                            LOGGER.warn("[RareCandyEssentials] Discord Gateway connect error: {}", error.getMessage());
                            lastDiagnostic.set("Connect failed: " + error.getMessage());
                            scheduleReconnect(DEFAULT_GATEWAY_URL);
                            return;
                        }
                        if (!running.get()) {
                            ws.sendClose(1000, "Stopped");
                            return;
                        }
                        socketRef.set(ws);
                        stateLabel.set("CONNECTED");
                    });
        } catch (Exception ex) {
            LOGGER.warn("[RareCandyEssentials] Discord Gateway init failure: {}", ex.getMessage());
            lastDiagnostic.set("Init failed: " + ex.getMessage());
            scheduleReconnect(DEFAULT_GATEWAY_URL);
        }
    }

    @Override
    public void onOpen(WebSocket webSocket) {
        frameBuffer.setLength(0);
        heartbeatAcked.set(true);
        webSocket.request(1);
    }

    @Override
    public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
        frameBuffer.append(data);
        if (last) {
            String raw = frameBuffer.toString();
            frameBuffer.setLength(0);
            handlePayload(webSocket, raw);
        }
        webSocket.request(1);
        return null;
    }

    @Override
    public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
        cancelScheduled(heartbeatTaskRef);
        socketRef.compareAndSet(webSocket, null);
        lastCloseCode.set(statusCode);
        String diag = DiscordSanitizer.describeCloseCode(statusCode);
        lastDiagnostic.set(diag);

        if (DiscordSanitizer.isNonRecoverableCloseCode(statusCode)) {
            running.set(false);
            stateLabel.set("STOPPED_FATAL");
            LOGGER.error("[RareCandyEssentials] Discord Gateway halted (non-recoverable): {}", diag);
            return null;
        }
        if (running.get()) {
            LOGGER.warn("[RareCandyEssentials] Discord Gateway closed ({}). Reconnecting...", diag);
            String target = (sessionId != null && resumeGatewayUrl != null) ? resumeGatewayUrl : DEFAULT_GATEWAY_URL;
            scheduleReconnect(target);
        } else {
            stateLabel.set("STOPPED");
        }
        return null;
    }

    @Override
    public void onError(WebSocket webSocket, Throwable error) {
        LOGGER.warn("[RareCandyEssentials] Discord Gateway socket error: {}",
                error != null ? error.getMessage() : "unknown");
        cancelScheduled(heartbeatTaskRef);
        socketRef.compareAndSet(webSocket, null);
        if (running.get()) {
            lastDiagnostic.set("Socket error: " + (error != null ? error.getMessage() : "unknown"));
            scheduleReconnect(DEFAULT_GATEWAY_URL);
        }
    }

    private void handlePayload(WebSocket ws, String rawJson) {
        try {
            JsonObject payload = JsonParser.parseString(rawJson).getAsJsonObject();
            if (payload.has("s") && !payload.get("s").isJsonNull()) {
                lastSequence = payload.get("s").getAsInt();
            }
            int op = payload.has("op") ? payload.get("op").getAsInt() : -1;
            switch (op) {
                case 10 -> handleHello(ws, payload.getAsJsonObject("d"));
                case 11 -> heartbeatAcked.set(true);
                case 1 -> sendHeartbeat(ws);
                case 7 -> {
                    lastDiagnostic.set("Gateway requested reconnect");
                    closeSocketQuietly(1000, "Reconnect");
                    scheduleReconnect((sessionId != null && resumeGatewayUrl != null) ? resumeGatewayUrl : DEFAULT_GATEWAY_URL);
                }
                case 9 -> {
                    boolean resumable = payload.has("d") && !payload.get("d").isJsonNull() && payload.get("d").getAsBoolean();
                    if (!resumable) {
                        sessionId = null;
                        resumeGatewayUrl = null;
                        lastSequence = null;
                    }
                    lastDiagnostic.set("Invalid session (resumable=" + resumable + ")");
                    closeSocketQuietly(1000, "Invalid session");
                    scheduleReconnect(DEFAULT_GATEWAY_URL);
                }
                case 0 -> {
                    String type = payload.has("t") && !payload.get("t").isJsonNull() ? payload.get("t").getAsString() : "";
                    JsonElement d = payload.get("d");
                    if (d != null && d.isJsonObject()) {
                        handleDispatch(type, d.getAsJsonObject());
                    }
                }
                default -> {
                }
            }
        } catch (Exception ex) {
            LOGGER.warn("[RareCandyEssentials] Failed handling Discord Gateway payload: {}", ex.getMessage());
        }
    }

    private void handleHello(WebSocket ws, JsonObject d) {
        long intervalMs = (d != null && d.has("heartbeat_interval")) ? d.get("heartbeat_interval").getAsLong() : 41250L;
        cancelScheduled(heartbeatTaskRef);
        heartbeatAcked.set(true);
        long initialDelay = Math.max(500L, (long) (intervalMs * ThreadLocalRandom.current().nextDouble(0.2, 0.9)));
        ScheduledFuture<?> future = scheduler.scheduleAtFixedRate(() -> {
            if (!running.get()) {
                return;
            }
            if (!heartbeatAcked.getAndSet(false)) {
                LOGGER.warn("[RareCandyEssentials] Discord Gateway heartbeat ACK missed; reconnecting zombie socket.");
                lastDiagnostic.set("Heartbeat timeout");
                closeSocketQuietly(4000, "Heartbeat timeout");
                scheduleReconnect((sessionId != null && resumeGatewayUrl != null) ? resumeGatewayUrl : DEFAULT_GATEWAY_URL);
                return;
            }
            WebSocket active = socketRef.get();
            if (active != null) {
                sendHeartbeat(active);
            }
        }, initialDelay, Math.max(5000L, intervalMs), TimeUnit.MILLISECONDS);
        heartbeatTaskRef.set(future);

        if (sessionId != null && lastSequence != null) {
            sendResume(ws);
        } else {
            sendIdentify(ws);
        }
    }

    private void sendHeartbeat(WebSocket ws) {
        JsonObject hb = new JsonObject();
        hb.addProperty("op", 1);
        if (lastSequence != null) {
            hb.addProperty("d", lastSequence);
        } else {
            hb.add("d", com.google.gson.JsonNull.INSTANCE);
        }
        sendJson(ws, hb);
    }

    private void sendIdentify(WebSocket ws) {
        JsonObject props = new JsonObject();
        props.addProperty("os", "linux");
        props.addProperty("browser", "RareCandyEssentials");
        props.addProperty("device", "RareCandyEssentials");

        JsonObject d = new JsonObject();
        d.addProperty("token", botToken);
        d.addProperty("intents", GATEWAY_INTENTS);
        d.add("properties", props);

        JsonObject packet = new JsonObject();
        packet.addProperty("op", 2);
        packet.add("d", d);
        sendJson(ws, packet);
    }

    private void sendResume(WebSocket ws) {
        JsonObject d = new JsonObject();
        d.addProperty("token", botToken);
        d.addProperty("session_id", sessionId);
        d.addProperty("seq", lastSequence);

        JsonObject packet = new JsonObject();
        packet.addProperty("op", 6);
        packet.add("d", d);
        sendJson(ws, packet);
    }

    private void handleDispatch(String type, JsonObject d) {
        if ("READY".equals(type)) {
            if (d.has("session_id") && !d.get("session_id").isJsonNull()) {
                sessionId = d.get("session_id").getAsString();
            }
            if (d.has("resume_gateway_url") && !d.get("resume_gateway_url").isJsonNull()) {
                resumeGatewayUrl = d.get("resume_gateway_url").getAsString();
            }
            String botTag = "";
            if (d.has("user") && d.get("user").isJsonObject()) {
                JsonObject user = d.getAsJsonObject("user");
                botUserId = user.has("id") ? user.get("id").getAsString() : "";
                String uname = user.has("username") ? user.get("username").getAsString() : "";
                String discrim = user.has("discriminator") ? user.get("discriminator").getAsString() : "0";
                botTag = "0".equals(discrim) ? uname : uname + "#" + discrim;
            }
            backoffSeconds.set(2);
            stateLabel.set("READY");
            lastDiagnostic.set("Connected as " + botTag);
            if (handler != null) {
                handler.onReady(botUserId, botTag);
            }
            return;
        }
        if ("RESUMED".equals(type)) {
            backoffSeconds.set(2);
            stateLabel.set("READY");
            lastDiagnostic.set("Session resumed");
            return;
        }
        if ("MESSAGE_CREATE".equals(type)) {
            if (d.has("webhook_id") && !d.get("webhook_id").isJsonNull()) {
                return;
            }
            if (!d.has("author") || !d.get("author").isJsonObject()) {
                return;
            }
            JsonObject author = d.getAsJsonObject("author");
            if (author.has("bot") && author.get("bot").getAsBoolean()) {
                return;
            }
            String authorId = author.has("id") ? author.get("id").getAsString() : "";
            if (!botUserId.isEmpty() && botUserId.equals(authorId)) {
                return;
            }
            String authorName = author.has("global_name") && !author.get("global_name").isJsonNull()
                    ? author.get("global_name").getAsString()
                    : (author.has("username") ? author.get("username").getAsString() : "DiscordUser");
            if (d.has("member") && d.get("member").isJsonObject()) {
                JsonObject member = d.getAsJsonObject("member");
                if (member.has("nick") && !member.get("nick").isJsonNull() && !member.get("nick").getAsString().isBlank()) {
                    authorName = member.get("nick").getAsString();
                }
            }
            String channelId = d.has("channel_id") && !d.get("channel_id").isJsonNull() ? d.get("channel_id").getAsString() : "";
            String guildId = d.has("guild_id") && !d.get("guild_id").isJsonNull() ? d.get("guild_id").getAsString() : "";
            String content = d.has("content") && !d.get("content").isJsonNull() ? d.get("content").getAsString() : "";
            List<String> roleIds = new ArrayList<>();
            if (d.has("member") && d.get("member").isJsonObject()) {
                JsonObject member = d.getAsJsonObject("member");
                if (member.has("roles") && member.get("roles").isJsonArray()) {
                    for (JsonElement roleEl : member.getAsJsonArray("roles")) {
                        if (!roleEl.isJsonNull()) {
                            roleIds.add(roleEl.getAsString());
                        }
                    }
                }
            }
            if (handler != null) {
                handler.onMessageCreate(new InboundMessage(channelId, guildId, authorId, authorName, content, roleIds));
            }
        }
    }

    private void scheduleReconnect(String targetUrl) {
        if (!running.get()) {
            return;
        }
        cancelScheduled(reconnectTaskRef);
        int delay = backoffSeconds.getAndUpdate(prev -> Math.min(MAX_BACKOFF_SECONDS, prev * 2));
        stateLabel.set("RECONNECTING");
        ScheduledFuture<?> future = scheduler.schedule(() -> connect(targetUrl), delay, TimeUnit.SECONDS);
        reconnectTaskRef.set(future);
    }

    private void sendJson(WebSocket ws, JsonObject json) {
        try {
            ws.sendText(GSON.toJson(json), true);
        } catch (Exception ex) {
            LOGGER.warn("[RareCandyEssentials] Discord Gateway send failed: {}", ex.getMessage());
        }
    }

    private void closeSocketQuietly(int code, String reason) {
        WebSocket ws = socketRef.getAndSet(null);
        if (ws != null) {
            try {
                ws.sendClose(code, reason);
            } catch (Exception ex) {
                LOGGER.debug("[RareCandyEssentials] Discord Gateway close notice: {}", ex.getMessage());
            }
        }
    }

    private static void cancelScheduled(AtomicReference<ScheduledFuture<?>> ref) {
        ScheduledFuture<?> existing = ref.getAndSet(null);
        if (existing != null) {
            existing.cancel(false);
        }
    }
}
