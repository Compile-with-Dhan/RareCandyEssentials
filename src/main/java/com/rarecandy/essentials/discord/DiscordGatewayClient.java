package com.rarecandy.essentials.discord;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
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
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

public final class DiscordGatewayClient implements WebSocket.Listener {

    public static final String DEFAULT_GATEWAY_URL = "wss://gateway.discord.gg/?v=10&encoding=json";
    public static final int GATEWAY_INTENTS = (1 << 0) | (1 << 9) | (1 << 15);
    private static final int MAX_BACKOFF_SECONDS = 60;
    private static final long STABLE_SESSION_MS = 15_000L;
    private static final Set<Integer> SESSION_RESET_CLOSE_CODES = Set.of(1000, 4002, 4003, 4007, 4009);
    private static final Set<Integer> DIAGNOSTIC_CLOSE_CODES = Set.of(4001, 4002, 4003);
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder().serializeNulls().create();

    public record InboundMessage(
            String channelId,
            String guildId,
            String authorId,
            String authorName,
            String content,
            List<String> roleIds,
            String messageId
    ) {
        public InboundMessage(
                String channelId,
                String guildId,
                String authorId,
                String authorName,
                String content,
                List<String> roleIds
        ) {
            this(channelId, guildId, authorId, authorName, content, roleIds, "");
        }
    }

    public interface MessageHandler {
        void onReady(String botUserId, String botTag);

        void onMessageCreate(InboundMessage message);
    }

    private final HttpClient httpClient;
    private final MessageHandler handler;
    private final ScheduledExecutorService scheduler;
    private final ExecutorService sendExecutor;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicBoolean heartbeatAcked = new AtomicBoolean(true);
    private final AtomicInteger backoffSeconds = new AtomicInteger(2);
    private final AtomicInteger lastCloseCode = new AtomicInteger(0);
    private final AtomicInteger lastOutboundOp = new AtomicInteger(-1);
    private final AtomicReference<String> lastOutboundKeys = new AtomicReference<>("none");
    private final AtomicReference<String> stateLabel = new AtomicReference<>("STOPPED");
    private final AtomicReference<String> lastDiagnostic = new AtomicReference<>("Not started");
    private final AtomicReference<WebSocket> activeSocket = new AtomicReference<>(null);
    private final AtomicLong activeGeneration = new AtomicLong(0L);
    private final AtomicReference<ScheduledFuture<?>> heartbeatTaskRef = new AtomicReference<>(null);
    private final AtomicReference<ScheduledFuture<?>> reconnectTaskRef = new AtomicReference<>(null);
    private final Object frameLock = new Object();
    private final StringBuilder frameBuffer = new StringBuilder();
    private final Object sendLock = new Object();

    private volatile String botToken = "";
    private volatile String botUserId = "";
    private volatile String sessionId = null;
    private volatile String resumeGatewayUrl = null;
    private volatile Integer lastSequence = null;
    private volatile long readyTimestampMs = 0L;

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
        this.sendExecutor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "rce-discord-send");
            t.setDaemon(true);
            return t;
        });
    }

    public static String normalizeGatewayUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            return DEFAULT_GATEWAY_URL;
        }
        String trimmed = rawUrl.trim();
        if (trimmed.contains("v=10") && trimmed.contains("encoding=json")) {
            return trimmed;
        }
        int qIdx = trimmed.indexOf('?');
        if (qIdx >= 0) {
            String base = trimmed.substring(0, qIdx);
            String query = trimmed.substring(qIdx + 1);
            StringBuilder sb = new StringBuilder(base).append('?').append(query);
            if (!query.isEmpty() && !query.endsWith("&")) {
                sb.append('&');
            }
            if (!query.contains("v=")) {
                sb.append("v=10&");
            }
            if (!query.contains("encoding=")) {
                sb.append("encoding=json");
            }
            String result = sb.toString();
            return result.endsWith("&") ? result.substring(0, result.length() - 1) : result;
        }
        return trimmed.endsWith("/") ? trimmed + "?v=10&encoding=json" : trimmed + "/?v=10&encoding=json";
    }

    public static String buildHeartbeatPayload(Integer sequence) {
        JsonObject hb = new JsonObject();
        hb.addProperty("op", 1);
        if (sequence != null) {
            hb.addProperty("d", sequence);
        } else {
            hb.add("d", JsonNull.INSTANCE);
        }
        return GSON.toJson(hb);
    }

    public static String buildIdentifyPayload(String token, int intents) {
        JsonObject props = new JsonObject();
        props.addProperty("os", System.getProperty("os.name", "linux"));
        props.addProperty("browser", "RareCandyEssentials");
        props.addProperty("device", "RareCandyEssentials");

        JsonObject d = new JsonObject();
        d.addProperty("token", token != null ? token : "");
        d.addProperty("intents", intents);
        d.add("properties", props);

        JsonObject packet = new JsonObject();
        packet.addProperty("op", 2);
        packet.add("d", d);
        return GSON.toJson(packet);
    }

    public static String buildPresencePayload(String activityName) {
        if (activityName == null || activityName.isBlank()) {
            return "";
        }
        JsonObject activity = new JsonObject();
        activity.addProperty("name", DiscordSanitizer.truncate(activityName.trim(), 128));
        activity.addProperty("type", 0);

        JsonArray activities = new JsonArray();
        activities.add(activity);

        JsonObject d = new JsonObject();
        d.add("since", JsonNull.INSTANCE);
        d.add("activities", activities);
        d.addProperty("status", "online");
        d.addProperty("afk", false);

        JsonObject packet = new JsonObject();
        packet.addProperty("op", 3);
        packet.add("d", d);
        return GSON.toJson(packet);
    }

    public static String buildResumePayload(String token, String sessionId, int sequence) {
        JsonObject d = new JsonObject();
        d.addProperty("token", token != null ? token : "");
        d.addProperty("session_id", sessionId != null ? sessionId : "");
        d.addProperty("seq", sequence);

        JsonObject packet = new JsonObject();
        packet.addProperty("op", 6);
        packet.add("d", d);
        return GSON.toJson(packet);
    }

    public static boolean shouldResetSessionOnClose(int statusCode) {
        return SESSION_RESET_CLOSE_CODES.contains(statusCode);
    }

    public Optional<String> appendFrameChunk(CharSequence data, boolean last) {
        synchronized (frameLock) {
            if (data != null) {
                frameBuffer.append(data);
            }
            if (!last) {
                return Optional.empty();
            }
            String assembled = frameBuffer.toString();
            frameBuffer.setLength(0);
            return Optional.of(assembled);
        }
    }

    public void resetSessionForCloseCode(int statusCode) {
        if (shouldResetSessionOnClose(statusCode)) {
            clearSessionState();
        }
    }

    public boolean canAttemptResume() {
        return sessionId != null && !sessionId.isBlank() && lastSequence != null;
    }

    public void seedSessionForTest(String sessionId, String resumeUrl, Integer sequence) {
        this.sessionId = sessionId;
        this.resumeGatewayUrl = resumeUrl;
        this.lastSequence = sequence;
    }

    public void start(String token) {
        if (token == null || token.isBlank()) {
            stateLabel.set("DISABLED");
            lastDiagnostic.set("No bot token configured");
            return;
        }
        this.botToken = token.trim();
        clearSessionState();
        this.backoffSeconds.set(2);
        this.lastCloseCode.set(0);
        this.readyTimestampMs = 0L;
        cancelScheduled(reconnectTaskRef);
        cancelScheduled(heartbeatTaskRef);
        if (running.compareAndSet(false, true)) {
            connect(DEFAULT_GATEWAY_URL);
        } else {
            activeGeneration.incrementAndGet();
            closeSocketQuietly(1000, "Reconnect requested");
            connect(DEFAULT_GATEWAY_URL);
        }
    }

    public void stop() {
        running.set(false);
        stateLabel.set("STOPPED");
        activeGeneration.incrementAndGet();
        cancelScheduled(heartbeatTaskRef);
        cancelScheduled(reconnectTaskRef);
        closeSocketQuietly(1000, "Server stopping");
        clearSessionState();
        synchronized (frameLock) {
            frameBuffer.setLength(0);
        }
    }

    public void shutdown() {
        stop();
        scheduler.shutdownNow();
        sendExecutor.shutdownNow();
    }

    public void updatePresence(String activityName) {
        WebSocket ws = activeSocket.get();
        if (ws == null || !running.get() || activityName == null || activityName.isBlank()) {
            return;
        }
        String payload = buildPresencePayload(activityName);
        if (!payload.isEmpty()) {
            enqueueSend(ws, 3, "since,activities,status,afk", payload);
        }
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
        long gen = activeGeneration.incrementAndGet();
        stateLabel.set("CONNECTING");
        lastDiagnostic.set("Connecting to Discord Gateway");
        String targetUrl = normalizeGatewayUrl(url);
        try {
            httpClient.newWebSocketBuilder()
                    .connectTimeout(Duration.ofSeconds(10))
                    .buildAsync(URI.create(targetUrl), this)
                    .whenComplete((ws, error) -> {
                        if (error != null) {
                            if (gen != activeGeneration.get() || !running.get()) {
                                return;
                            }
                            LOGGER.warn("[RareCandyEssentials] Discord Gateway connect error: {}", error.getMessage());
                            lastDiagnostic.set("Connect failed: " + error.getMessage());
                            scheduleReconnect(DEFAULT_GATEWAY_URL);
                            return;
                        }
                        if (gen != activeGeneration.get() || !running.get()) {
                            sendCloseSafe(ws, 1000, "Superseded");
                            return;
                        }
                        WebSocket previous = activeSocket.getAndSet(ws);
                        if (previous != null && previous != ws) {
                            sendCloseSafe(previous, 1000, "Superseded");
                        }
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
        if (!running.get()) {
            sendCloseSafe(webSocket, 1000, "Stopped");
            return;
        }
        activeSocket.compareAndSet(null, webSocket);
        WebSocket current = activeSocket.get();
        if (current != null && current != webSocket) {
            sendCloseSafe(webSocket, 1000, "Stale socket");
            return;
        }
        synchronized (frameLock) {
            frameBuffer.setLength(0);
        }
        heartbeatAcked.set(true);
        webSocket.request(1);
    }

    @Override
    public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
        WebSocket current = activeSocket.get();
        if (current != null && current != webSocket) {
            return null;
        }
        Optional<String> assembled = appendFrameChunk(data, last);
        if (assembled.isPresent()) {
            handlePayload(webSocket, assembled.get());
        }
        webSocket.request(1);
        return null;
    }

    @Override
    public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
        if (!activeSocket.compareAndSet(webSocket, null)) {
            LOGGER.debug("[RareCandyEssentials] Ignoring close event from superseded Discord WebSocket (code {}).", statusCode);
            return null;
        }
        cancelScheduled(heartbeatTaskRef);
        synchronized (frameLock) {
            frameBuffer.setLength(0);
        }
        lastCloseCode.set(statusCode);
        String diag = DiscordSanitizer.describeCloseCode(statusCode);
        lastDiagnostic.set(diag);

        if (DIAGNOSTIC_CLOSE_CODES.contains(statusCode)) {
            LOGGER.warn("[RareCandyEssentials] Discord Gateway protocol close code {}: lastOp={}, lastKeys=[{}]",
                    statusCode, lastOutboundOp.get(), lastOutboundKeys.get());
        }

        if (DiscordSanitizer.isNonRecoverableCloseCode(statusCode)) {
            running.set(false);
            clearSessionState();
            stateLabel.set("STOPPED_FATAL");
            LOGGER.error("[RareCandyEssentials] Discord Gateway halted (non-recoverable): {}", diag);
            return null;
        }

        resetSessionForCloseCode(statusCode);

        long now = System.currentTimeMillis();
        if (readyTimestampMs > 0L && (now - readyTimestampMs) >= STABLE_SESSION_MS && !DIAGNOSTIC_CLOSE_CODES.contains(statusCode)) {
            backoffSeconds.set(2);
        }
        readyTimestampMs = 0L;

        if (running.get()) {
            LOGGER.warn("[RareCandyEssentials] Discord Gateway closed ({}). Reconnecting...", diag);
            String target = canAttemptResume() && resumeGatewayUrl != null ? resumeGatewayUrl : DEFAULT_GATEWAY_URL;
            scheduleReconnect(target);
        } else {
            stateLabel.set("STOPPED");
        }
        return null;
    }

    @Override
    public void onError(WebSocket webSocket, Throwable error) {
        if (!activeSocket.compareAndSet(webSocket, null)) {
            LOGGER.debug("[RareCandyEssentials] Ignoring error from superseded Discord WebSocket: {}",
                    error != null ? error.getMessage() : "unknown");
            return;
        }
        LOGGER.warn("[RareCandyEssentials] Discord Gateway socket error: {}",
                error != null ? error.getMessage() : "unknown");
        cancelScheduled(heartbeatTaskRef);
        synchronized (frameLock) {
            frameBuffer.setLength(0);
        }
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
                case 11 -> {
                    heartbeatAcked.set(true);
                    if (readyTimestampMs > 0L && (System.currentTimeMillis() - readyTimestampMs) >= STABLE_SESSION_MS) {
                        backoffSeconds.set(2);
                    }
                }
                case 1 -> sendHeartbeat(ws);
                case 7 -> {
                    lastDiagnostic.set("Gateway requested reconnect");
                    String target = canAttemptResume() && resumeGatewayUrl != null ? resumeGatewayUrl : DEFAULT_GATEWAY_URL;
                    activeGeneration.incrementAndGet();
                    closeSocketQuietly(1000, "Reconnect");
                    scheduleReconnect(target);
                }
                case 9 -> {
                    boolean resumable = payload.has("d") && !payload.get("d").isJsonNull() && payload.get("d").getAsBoolean();
                    if (!resumable) {
                        clearSessionState();
                    }
                    lastDiagnostic.set("Invalid session (resumable=" + resumable + ")");
                    activeGeneration.incrementAndGet();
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
            WebSocket active = activeSocket.get();
            if (active == null) {
                return;
            }
            if (!heartbeatAcked.getAndSet(false)) {
                LOGGER.warn("[RareCandyEssentials] Discord Gateway heartbeat ACK missed; reconnecting zombie socket.");
                lastDiagnostic.set("Heartbeat timeout");
                String target = canAttemptResume() && resumeGatewayUrl != null ? resumeGatewayUrl : DEFAULT_GATEWAY_URL;
                activeGeneration.incrementAndGet();
                closeSocketQuietly(4000, "Heartbeat timeout");
                scheduleReconnect(target);
                return;
            }
            sendHeartbeat(active);
        }, initialDelay, Math.max(5000L, intervalMs), TimeUnit.MILLISECONDS);
        heartbeatTaskRef.set(future);

        if (canAttemptResume()) {
            sendResume(ws);
        } else {
            sendIdentify(ws);
        }
    }

    private void sendHeartbeat(WebSocket ws) {
        enqueueSend(ws, 1, "d", buildHeartbeatPayload(lastSequence));
    }

    private void sendIdentify(WebSocket ws) {
        enqueueSend(ws, 2, "token,intents,properties", buildIdentifyPayload(botToken, GATEWAY_INTENTS));
    }

    private void sendResume(WebSocket ws) {
        Integer seq = lastSequence;
        if (sessionId == null || sessionId.isBlank() || seq == null) {
            sendIdentify(ws);
            return;
        }
        enqueueSend(ws, 6, "token,session_id,seq", buildResumePayload(botToken, sessionId, seq));
    }

    private void enqueueSend(WebSocket ws, int op, String keysSummary, String json) {
        if (ws == null || json == null || json.isBlank() || sendExecutor.isShutdown()) {
            return;
        }
        sendExecutor.execute(() -> {
            synchronized (sendLock) {
                WebSocket current = activeSocket.get();
                if (current != ws || !running.get()) {
                    return;
                }
                lastOutboundOp.set(op);
                lastOutboundKeys.set(keysSummary);
                try {
                    CompletableFuture<WebSocket> future = ws.sendText(json, true);
                    future.get(5L, TimeUnit.SECONDS);
                } catch (Exception ex) {
                    LOGGER.warn("[RareCandyEssentials] Discord Gateway send failed (op {}): {}", op, ex.getMessage());
                }
            }
        });
    }

    private void handleDispatch(String type, JsonObject d) {
        if ("READY".equals(type)) {
            if (d.has("session_id") && !d.get("session_id").isJsonNull()) {
                sessionId = d.get("session_id").getAsString();
            }
            if (d.has("resume_gateway_url") && !d.get("resume_gateway_url").isJsonNull()) {
                resumeGatewayUrl = normalizeGatewayUrl(d.get("resume_gateway_url").getAsString());
            }
            String botTag = "";
            if (d.has("user") && d.get("user").isJsonObject()) {
                JsonObject user = d.getAsJsonObject("user");
                botUserId = user.has("id") ? user.get("id").getAsString() : "";
                String uname = user.has("username") ? user.get("username").getAsString() : "";
                String discrim = user.has("discriminator") ? user.get("discriminator").getAsString() : "0";
                botTag = "0".equals(discrim) ? uname : uname + "#" + discrim;
            }
            readyTimestampMs = System.currentTimeMillis();
            stateLabel.set("READY");
            lastDiagnostic.set("Connected as " + botTag);
            if (handler != null) {
                handler.onReady(botUserId, botTag);
            }
            return;
        }
        if ("RESUMED".equals(type)) {
            readyTimestampMs = System.currentTimeMillis();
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
            String messageId = d.has("id") && !d.get("id").isJsonNull() ? d.get("id").getAsString() : "";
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
                handler.onMessageCreate(new InboundMessage(channelId, guildId, authorId, authorName, content, roleIds, messageId));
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

    private void clearSessionState() {
        sessionId = null;
        resumeGatewayUrl = null;
        lastSequence = null;
    }

    private void closeSocketQuietly(int code, String reason) {
        WebSocket ws = activeSocket.getAndSet(null);
        sendCloseSafe(ws, code, reason);
    }

    private static void sendCloseSafe(WebSocket ws, int code, String reason) {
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
