package com.rarecandy.essentials.service;

import com.rarecandy.essentials.chat.TablistService;
import com.rarecandy.essentials.config.DiscordConfig;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.discord.DiscordBridgeService;
import com.rarecandy.essentials.discord.DiscordSanitizer;
import com.rarecandy.essentials.storage.EssentialsDatabase;
import com.rarecandy.essentials.storage.SpawnService;
import com.rarecandy.essentials.storage.UserRepository;
import com.rarecandy.rarecandyapi.bridge.OptionalMods;
import com.rarecandy.rarecandyapi.util.TimeUtil;
import net.minecraft.server.MinecraftServer;
import net.neoforged.fml.ModList;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class DiagnosticsDumpService {

    private static final DateTimeFormatter FILE_TS = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneOffset.UTC);

    private DiagnosticsDumpService() {
    }

    public static String redactDumpText(String rawText) {
        if (rawText == null || rawText.isEmpty()) {
            return "";
        }
        DiscordConfig.DiscordSnapshot discord = DiscordConfig.get();
        EssentialsConfig.ConfigSnapshot main = EssentialsConfig.get();
        String out = DiscordSanitizer.redactSecrets(
                rawText,
                discord.botToken(),
                discord.chatWebhookUrl(),
                discord.moderationWebhookUrl(),
                main.moderationWebhookUrl()
        );
        return out.replaceAll("(?i)(password|passwd|secret|token|bot_token)\\s*[=:]\\s*\\S+", "$1=[REDACTED]");
    }

    public static String buildDumpContent(MinecraftServer server, String essentialsVersion) {
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        DiscordConfig.DiscordSnapshot discord = DiscordConfig.get();
        DiscordBridgeService.StatusSnapshot ds = DiscordBridgeService.getStatusSnapshot();
        long avgNanos = server != null ? server.getAverageTickTimeNanos() : 0L;
        double mspt = DiagnosticsAndWorldService.computeMspt(avgNanos);
        double tps = DiagnosticsAndWorldService.computeTps(avgNanos);
        Runtime rt = Runtime.getRuntime();
        long usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L);
        long maxMb = rt.maxMemory() / (1024L * 1024L);

        List<String> enabledModules = new ArrayList<>();
        for (Map.Entry<String, Boolean> entry : config.modules().entrySet()) {
            if (Boolean.TRUE.equals(entry.getValue())) {
                enabledModules.add(entry.getKey());
            }
        }

        StringBuilder sb = new StringBuilder();
        sb.append("=== RareCandyEssentials Diagnostic Dump ===\n");
        sb.append("Timestamp (UTC): ").append(Instant.now()).append('\n');
        sb.append("RareCandyEssentials: ").append(essentialsVersion).append('\n');
        sb.append("RareCandyAPI: ").append(resolveModVersion("rarecandyapi")).append('\n');
        sb.append("Minecraft: ").append(server != null ? server.getServerVersion() : "unknown").append('\n');
        sb.append("Java: ").append(System.getProperty("java.version")).append('\n');
        sb.append("Database Backend: ").append(EssentialsDatabase.getBackendName()).append('\n');
        sb.append("TPS: ").append(String.format("%.2f", tps)).append(" | MSPT: ").append(String.format("%.2f", mspt)).append('\n');
        sb.append("Heap MB: ").append(usedMb).append('/').append(maxMb).append('\n');
        sb.append("Uptime: ").append(TimeUtil.formatCompact(DiagnosticsAndWorldService.getUptimeMillis())).append('\n');
        sb.append("Active Modules: ").append(String.join(", ", enabledModules)).append('\n');
        sb.append("Integrations: luckperms=").append(OptionalMods.isLuckPermsPresent())
                .append(" impactor=").append(OptionalMods.isImpactorPresent())
                .append(" ecobridge=").append(OptionalMods.isEcoBridgePresent())
                .append(" pixelmon=").append(OptionalMods.isPixelmonPresent()).append('\n');
        sb.append("Tablist: ").append(TablistService.getStatusSummary()).append('\n');
        sb.append("Counts: users=").append(UserRepository.getLoadedCount())
                .append(" spawns=").append(SpawnService.size())
                .append(" warps=").append(WarpService.size())
                .append(" kits=").append(KitService.size())
                .append(" signs=").append(EssentialsSignService.size())
                .append(" discordLinks=").append(ds.linkedCount()).append('\n');
        sb.append("Discord: module=").append(ds.moduleEnabled())
                .append(" configEnabled=").append(ds.configEnabled())
                .append(" tokenConfigured=").append(ds.tokenConfigured())
                .append(" state=").append(ds.gatewayState())
                .append(" closeCode=").append(ds.lastCloseCode())
                .append(" consoleAttached=").append(ds.consoleAttached()).append('\n');
        sb.append("Discord Diagnostic: ").append(ds.lastDiagnostic()).append('\n');
        sb.append("Discord NickSync=").append(discord.syncDiscordNicknames())
                .append(" BanSync=").append(discord.syncBansToDiscord())
                .append(" LinkToJoin=").append(discord.requireLinkToJoin())
                .append(" TopicUpdater=").append(discord.channelTopicUpdaterEnabled()).append('\n');
        return redactDumpText(sb.toString());
    }

    public static Path writeDumpFile(Path configRoot, String content) throws Exception {
        Path dumpDir = EssentialsConfig.resolveModDir(configRoot).resolve("dumps");
        Files.createDirectories(dumpDir);
        Path dumpFile = dumpDir.resolve("dump-" + FILE_TS.format(Instant.now()) + ".txt");
        Files.writeString(dumpFile, redactDumpText(content), StandardCharsets.UTF_8);
        return dumpFile;
    }

    private static String resolveModVersion(String modId) {
        try {
            ModList modList = ModList.get();
            if (modList == null) {
                return "unknown";
            }
            return modList.getModContainerById(modId)
                    .map(c -> c.getModInfo().getVersion().toString())
                    .orElse("missing");
        } catch (Exception ex) {
            return "unknown";
        }
    }
}
