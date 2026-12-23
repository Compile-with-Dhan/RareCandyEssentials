package com.rarecandy.essentials.service;

import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.storage.EssentialsDatabase;
import com.rarecandy.rarecandyapi.database.DatabaseManager;
import com.rarecandy.rarecandyapi.scheduler.Scheduler;
import com.rarecandy.rarecandyapi.text.MessageUtil;
import com.rarecandy.rarecandyapi.text.TextBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public final class MailService {

    public enum SendStatus {
        SENT,
        TOO_LONG,
        INBOX_FULL,
        IGNORED,
        DB_UNAVAILABLE
    }

    private MailService() {
    }

    public static SendStatus sendMailSync(
            UUID recipientUuid,
            UUID senderUuid,
            String senderName,
            String message,
            boolean senderIgnoreExempt
    ) {
        if (!DatabaseManager.isAvailable()) {
            return SendStatus.DB_UNAVAILABLE;
        }
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        if (message == null || message.isBlank() || message.length() > config.mailMaxLength()) {
            return SendStatus.TOO_LONG;
        }
        if (senderUuid != null && !senderIgnoreExempt && IgnoreService.isIgnoring(recipientUuid, senderUuid)) {
            return SendStatus.IGNORED;
        }
        int existing = EssentialsDatabase.countMailSync(recipientUuid);
        if (existing >= config.mailMaxInboxPerPlayer()) {
            return SendStatus.INBOX_FULL;
        }
        boolean inserted = EssentialsDatabase.insertMailSync(
                recipientUuid,
                senderUuid,
                senderName,
                message.trim(),
                System.currentTimeMillis()
        );
        return inserted ? SendStatus.SENT : SendStatus.DB_UNAVAILABLE;
    }

    public static CompletableFuture<Integer> sendAllMailAsync(UUID senderUuid, String senderName, String message) {
        return DatabaseManager.supplyAsyncDbTask(() -> {
            List<UUID> users = EssentialsDatabase.loadAllUserUuidsSync();
            long now = System.currentTimeMillis();
            int sent = 0;
            for (UUID target : users) {
                if (EssentialsDatabase.insertMailSync(target, senderUuid, senderName, message.trim(), now)) {
                    sent++;
                }
            }
            return sent;
        }, 0);
    }

    public static void notifyUnreadOnJoin(ServerPlayer player) {
        if (player == null || !EssentialsConfig.get().isModuleEnabled("mail") || !EssentialsConfig.get().mailNotifyOnJoin()) {
            return;
        }
        UUID uuid = player.getUUID();
        EssentialsDatabase.countUnreadMailAsync(uuid).thenAccept(count -> {
            if (count == null || count <= 0) {
                return;
            }
            Scheduler.sync(() -> {
                if (player.hasDisconnected()) {
                    return;
                }
                LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
                String body = LocaleConfig.render(locale.mailLoginNotice(), Map.of("count", String.valueOf(count)));
                Component notice = TextBuilder.create()
                        .text(LocaleConfig.withPrefix(locale, body))
                        .text(locale.mailLoginButton())
                        .clickRunCommand("/mail read")
                        .hoverText("&eRun /mail read")
                        .build();
                MessageUtil.send(player, notice);
            });
        });
    }
}
