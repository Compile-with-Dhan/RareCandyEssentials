package com.rarecandy.essentials;

import com.rarecandy.essentials.config.DiscordConfig;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.customcmd.CustomCommandConfig;
import com.rarecandy.essentials.customcmd.CustomCommandService;
import com.rarecandy.essentials.customcmd.CustomCommandValidator;
import com.rarecandy.essentials.kits.KitConfigStore;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CustomCommandBridgeTest {

    @Test
    void validatesTypedArgumentsStrictly() {
        CustomCommandValidator.ArgSpec slotSpec = CustomCommandValidator.parseArgSpec("slot:int(1..6)").orElseThrow();
        assertTrue(CustomCommandValidator.validateArg(slotSpec, "1", false).valid());
        assertTrue(CustomCommandValidator.validateArg(slotSpec, "6", false).valid());
        assertFalse(CustomCommandValidator.validateArg(slotSpec, "0", false).valid());
        assertFalse(CustomCommandValidator.validateArg(slotSpec, "7", false).valid());
        assertFalse(CustomCommandValidator.validateArg(slotSpec, "abc", false).valid());

        CustomCommandValidator.ArgSpec wordSpec = CustomCommandValidator.parseArgSpec("species:word").orElseThrow();
        assertTrue(CustomCommandValidator.validateArg(wordSpec, "pikachu", false).valid());
        assertFalse(CustomCommandValidator.validateArg(wordSpec, "pikachu; op Steve", false).valid());
        assertFalse(CustomCommandValidator.validateArg(wordSpec, "a b", false).valid());

        CustomCommandValidator.ArgSpec playerSpec = CustomCommandValidator.parseArgSpec("target:player").orElseThrow();
        assertTrue(CustomCommandValidator.validateArg(playerSpec, "Trainer_01", false).valid());
        assertFalse(CustomCommandValidator.validateArg(playerSpec, "@a", false).valid());
        assertFalse(CustomCommandValidator.validateArg(playerSpec, "Bad Name", false).valid());

        CustomCommandValidator.ArgSpec greedySpec = CustomCommandValidator.parseArgSpec("msg:greedy").orElseThrow();
        assertTrue(CustomCommandValidator.validateArg(greedySpec, "hello everyone", false).valid());
        assertFalse(CustomCommandValidator.validateArg(greedySpec, "hello @a", false).valid());
        assertFalse(CustomCommandValidator.validateArg(greedySpec, "hello @e[type=villager]", false).valid());
        assertTrue(CustomCommandValidator.validateArg(greedySpec, "hello @a", true).valid());
        assertFalse(CustomCommandValidator.validateArg(greedySpec, "line1\nline2", true).valid());
        assertFalse(CustomCommandValidator.validateArg(greedySpec, "bad\0text", true).valid());
    }

    @Test
    void rejectsReservedCommandNamesAndSubstitutesPlaceholders() {
        assertTrue(CustomCommandValidator.isValidCommandName("endbattle"));
        assertTrue(CustomCommandValidator.isValidCommandName("poke_heal-1"));
        assertFalse(CustomCommandValidator.isValidCommandName("ess"));
        assertFalse(CustomCommandValidator.isValidCommandName("rarecandyessentials"));
        assertFalse(CustomCommandValidator.isValidCommandName("bad name"));

        UUID uuid = UUID.fromString("aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee");
        CustomCommandValidator.ExecutionContext ctx = new CustomCommandValidator.ExecutionContext(
                "Ash", uuid, "minecraft:overworld", 10, 64, -20, List.of("3", "pikachu")
        );
        String line = CustomCommandValidator.renderExecutionLine(
                "/ivs {player} {arg1} {arg2} {world} {x} {y} {z} {uuid} | {args}", ctx
        );
        assertEquals("ivs Ash 3 pikachu minecraft:overworld 10 64 -20 aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee | 3 pikachu", line);
    }

    @Test
    void enforcesBattleGuardCooldownAndStrictLuckPerms() {
        assertTrue(CustomCommandValidator.canBypassBattle(false, true, false));
        assertFalse(CustomCommandValidator.canBypassBattle(true, true, false));
        assertTrue(CustomCommandValidator.canBypassBattle(true, true, true));
        assertTrue(CustomCommandValidator.canBypassBattle(true, false, false));

        UUID uuid = UUID.randomUUID();
        CustomCommandService.clearAll();
        long now = 50_000L;
        CustomCommandService.setCooldown(uuid, "pokehealme", now + 30_000L);
        assertEquals(30_000L, CustomCommandService.getRemainingCooldownMillis(uuid, "pokehealme", now));
        assertEquals(0L, CustomCommandService.getRemainingCooldownMillis(uuid, "pokehealme", now + 30_001L));
        CustomCommandService.unloadPlayer(uuid);
        assertEquals(0L, CustomCommandService.getRemainingCooldownMillis(uuid, "pokehealme", now));

        assertFalse(EssentialsPermissions.evaluateStrictPermission(true, true, true, null, true, 0, 0));
        assertTrue(EssentialsPermissions.evaluateStrictPermission(true, true, true, Boolean.TRUE, false, 0, 0));
        assertFalse(EssentialsPermissions.evaluateStrictPermission(true, true, true, Boolean.FALSE, true, 4, 0));
        assertTrue(EssentialsPermissions.evaluateStrictPermission(true, true, true, null, true, 2, 2));
    }

    @Test
    void generatesNewTomlConfigsWithoutOverwritingExistingCoreOrDiscord(@TempDir Path tempDir) throws Exception {
        EssentialsConfig.load(tempDir);
        DiscordConfig.load(tempDir);

        Path discordFile = DiscordConfig.resolveDiscordFile(tempDir);
        String customDiscord = Files.readString(discordFile, StandardCharsets.UTF_8)
                .replace("bot_token = \"\"", "bot_token = \"KEEP_THIS_SECRET\"");
        Files.writeString(discordFile, customDiscord, StandardCharsets.UTF_8);

        Path coreFile = EssentialsConfig.resolveSectionFile(tempDir, "core.toml");
        String customCore = Files.readString(coreFile, StandardCharsets.UTF_8)
                .replace("debug = false", "debug = true");
        Files.writeString(coreFile, customCore, StandardCharsets.UTF_8);

        KitConfigStore.LoadedData kits = KitConfigStore.loadAll(tempDir, Map.of());
        CustomCommandConfig.Snapshot custom = CustomCommandConfig.load(tempDir);

        assertTrue(kits.categories().size() >= 4);
        assertTrue(custom.enabled());
        assertTrue(custom.commands().containsKey("endbattle"));
        assertTrue(custom.commands().containsKey("pokehealme"));
        assertTrue(custom.commands().containsKey("openpc"));
        assertTrue(custom.commands().containsKey("checkslot"));
        assertFalse(custom.commands().get("endbattle").enabled());
        assertFalse(custom.commands().get("endbattle").blockInBattle());
        assertTrue(custom.commands().get("pokehealme").blockInBattle());

        assertTrue(Files.readString(discordFile, StandardCharsets.UTF_8).contains("KEEP_THIS_SECRET"));
        assertTrue(Files.readString(coreFile, StandardCharsets.UTF_8).contains("debug = true"));
    }
}
