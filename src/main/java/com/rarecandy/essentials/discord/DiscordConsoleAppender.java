package com.rarecandy.essentials.discord;

import com.mojang.logging.LogUtils;
import com.rarecandy.essentials.config.DiscordConfig;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Configuration;
import org.apache.logging.log4j.core.config.LoggerConfig;
import org.apache.logging.log4j.core.config.Property;
import org.slf4j.Logger;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public final class DiscordConsoleAppender extends AbstractAppender {

    public static final String APPENDER_NAME = "RareCandyEssentialsDiscordConsole";
    private static final int MAX_QUEUE_SIZE = 200;
    private static final int MAX_BATCH_CHARS = 1880;
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneOffset.UTC);
    private static final Logger LOGGER = LogUtils.getLogger();

    private final DiscordRestClient restClient;
    private final ConcurrentLinkedQueue<String> queue = new ConcurrentLinkedQueue<>();
    private final AtomicInteger queueSize = new AtomicInteger(0);
    private final ScheduledExecutorService flusher;
    private volatile ScheduledFuture<?> flushTask;
    private volatile boolean attached = false;

    public DiscordConsoleAppender(DiscordRestClient restClient) {
        super(APPENDER_NAME, null, null, true, Property.EMPTY_ARRAY);
        this.restClient = restClient;
        this.flusher = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "rce-discord-console");
            t.setDaemon(true);
            return t;
        });
    }

    public synchronized void attach(long intervalMillis) {
        if (attached) {
            return;
        }
        try {
            LoggerContext ctx = (LoggerContext) LogManager.getContext(false);
            Configuration config = ctx.getConfiguration();
            this.start();
            config.addAppender(this);
            LoggerConfig root = config.getRootLogger();
            root.addAppender(this, null, null);
            ctx.updateLoggers();
            long safeInterval = Math.max(500L, Math.min(30_000L, intervalMillis));
            flushTask = flusher.scheduleAtFixedRate(this::flushBatch, safeInterval, safeInterval, TimeUnit.MILLISECONDS);
            attached = true;
        } catch (Exception ex) {
            LOGGER.warn("[RareCandyEssentials] Failed to attach Discord console appender: {}", ex.getMessage());
        }
    }

    public synchronized void detach() {
        if (!attached) {
            return;
        }
        attached = false;
        if (flushTask != null) {
            flushTask.cancel(false);
            flushTask = null;
        }
        try {
            LoggerContext ctx = (LoggerContext) LogManager.getContext(false);
            Configuration config = ctx.getConfiguration();
            LoggerConfig root = config.getRootLogger();
            root.removeAppender(APPENDER_NAME);
            this.stop();
            ctx.updateLoggers();
        } catch (Exception ex) {
            LOGGER.warn("[RareCandyEssentials] Failed to detach Discord console appender: {}", ex.getMessage());
        }
        queue.clear();
        queueSize.set(0);
    }

    public void shutdown() {
        detach();
        flusher.shutdownNow();
    }

    @Override
    public void append(LogEvent event) {
        if (!attached || event == null || event.getMessage() == null) {
            return;
        }
        DiscordConfig.DiscordSnapshot cfg = DiscordConfig.get();
        if (!cfg.isConnectable() || !cfg.consoleRelayEnabled() || cfg.consoleChannelId().isBlank()) {
            return;
        }
        String raw = event.getMessage().getFormattedMessage();
        if (raw == null || raw.isBlank()) {
            return;
        }
        if (raw.contains("Discord REST") || raw.contains("Discord Gateway") || raw.contains("Discord console appender")) {
            return;
        }
        if (DiscordSanitizer.matchesAnyFilterPattern(raw, cfg.consoleFilterPatterns())) {
            return;
        }
        String sanitized = DiscordSanitizer.redactSecrets(
                raw,
                cfg.botToken(),
                cfg.chatWebhookUrl(),
                cfg.moderationWebhookUrl()
        );
        sanitized = sanitized.replace("```", "'''");
        String ts = TIME_FMT.format(Instant.ofEpochMilli(event.getTimeMillis()));
        String level = event.getLevel() != null ? event.getLevel().name() : "INFO";
        String line = "[" + ts + " " + level + "] " + DiscordSanitizer.truncate(sanitized, 380);
        queue.offer(line);
        while (queueSize.incrementAndGet() > MAX_QUEUE_SIZE) {
            if (queue.poll() != null) {
                queueSize.decrementAndGet();
            } else {
                break;
            }
        }
    }

    private void flushBatch() {
        if (!attached || queue.isEmpty()) {
            return;
        }
        DiscordConfig.DiscordSnapshot cfg = DiscordConfig.get();
        if (!cfg.isConnectable() || !cfg.consoleRelayEnabled() || cfg.consoleChannelId().isBlank()) {
            queue.clear();
            queueSize.set(0);
            return;
        }
        StringBuilder batch = new StringBuilder();
        String line;
        while ((line = queue.poll()) != null) {
            queueSize.decrementAndGet();
            if (batch.length() + line.length() + 1 > MAX_BATCH_CHARS) {
                sendCodeBlock(cfg.consoleChannelId(), batch.toString());
                batch.setLength(0);
            }
            if (!batch.isEmpty()) {
                batch.append('\n');
            }
            batch.append(line);
        }
        if (!batch.isEmpty()) {
            sendCodeBlock(cfg.consoleChannelId(), batch.toString());
        }
    }

    private void sendCodeBlock(String channelId, String text) {
        List<String> chunks = DiscordSanitizer.chunkMessage(text, MAX_BATCH_CHARS);
        for (String chunk : chunks) {
            restClient.sendChannelMessage(channelId, "```text\n" + chunk + "\n```", true);
        }
    }
}
