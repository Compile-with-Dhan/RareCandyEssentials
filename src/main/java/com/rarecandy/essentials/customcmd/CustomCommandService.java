package com.rarecandy.essentials.customcmd;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.logging.LogUtils;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.discord.CapturingCommandSource;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.util.PlayerLookupService;
import com.rarecandy.rarecandyapi.bridge.OptionalMods;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import com.rarecandy.rarecandyapi.economy.EconomyHelper;
import com.rarecandy.rarecandyapi.pokemon.PokemonHelper;
import com.rarecandy.rarecandyapi.util.TimeUtil;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class CustomCommandService {

    public static final int MAX_RECURSION_DEPTH = 2;
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final ConcurrentHashMap<String, Long> COOLDOWNS = new ConcurrentHashMap<>();
    private static final ThreadLocal<Integer> RECURSION_DEPTH = ThreadLocal.withInitial(() -> 0);
    private static final Set<String> REGISTERED_ROOTS = ConcurrentHashMap.newKeySet();

    private CustomCommandService() {
    }

    public static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        REGISTERED_ROOTS.clear();
        CustomCommandConfig.Snapshot snapshot = CustomCommandConfig.get();
        if (!snapshot.enabled()) {
            return;
        }
        for (CustomCommandConfig.CustomCommandDef def : snapshot.commands().values()) {
            if (!def.enabled()) {
                continue;
            }
            Set<String> literals = new LinkedHashSet<>();
            literals.add(def.name());
            for (String alias : def.aliases()) {
                if (CustomCommandValidator.isValidCommandName(alias)) {
                    literals.add(alias.trim().toLowerCase(Locale.ROOT));
                }
            }
            List<CustomCommandValidator.ArgSpec> specs = parseAllSpecs(def);
            for (String literal : literals) {
                dispatcher.register(buildCommandTree(literal, def, specs));
                REGISTERED_ROOTS.add(literal);
            }
        }
        if (!REGISTERED_ROOTS.isEmpty()) {
            LOGGER.info("[RareCandyEssentials] Registered {} custom command literal(s) from custom_commands.toml.",
                    REGISTERED_ROOTS.size());
        }
    }

    public static boolean isRootRegistered(String name) {
        return name != null && REGISTERED_ROOTS.contains(name.trim().toLowerCase(Locale.ROOT));
    }

    private static List<CustomCommandValidator.ArgSpec> parseAllSpecs(CustomCommandConfig.CustomCommandDef def) {
        List<CustomCommandValidator.ArgSpec> specs = new ArrayList<>();
        for (String rawSpec : def.args()) {
            Optional<CustomCommandValidator.ArgSpec> parsed = CustomCommandValidator.parseArgSpec(rawSpec);
            if (parsed.isPresent()) {
                specs.add(parsed.get());
            } else {
                LOGGER.warn("[RareCandyEssentials] Ignoring invalid arg spec '{}' on custom command '{}'.",
                        rawSpec, def.name());
            }
        }
        return specs;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildCommandTree(
            String literal,
            CustomCommandConfig.CustomCommandDef def,
            List<CustomCommandValidator.ArgSpec> specs
    ) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal(literal)
                .requires(source -> {
                    if (source.getEntity() instanceof ServerPlayer player) {
                        return EssentialsPermissions.hasCustomCommandAccess(player, def.permission());
                    }
                    return source.hasPermission(EssentialsPermissions.OP_ADMIN);
                });

        if (specs.isEmpty()) {
            root.executes(ctx -> executeFromBrigadier(ctx, def, specs));
            return root;
        }

        ArgumentBuilder<CommandSourceStack, ?> chain = null;
        for (int i = specs.size() - 1; i >= 0; i--) {
            CustomCommandValidator.ArgSpec spec = specs.get(i);
            ArgumentBuilder<CommandSourceStack, ?> node = createArgumentNode(spec);
            if (chain == null) {
                node.executes(ctx -> executeFromBrigadier(ctx, def, specs));
            } else {
                node.then(chain);
            }
            chain = node;
        }
        root.then(chain);
        return root;
    }

    private static ArgumentBuilder<CommandSourceStack, ?> createArgumentNode(CustomCommandValidator.ArgSpec spec) {
        return switch (spec.type()) {
            case PLAYER -> Commands.argument(spec.name(), StringArgumentType.word())
                    .suggests(CommandHelper.suggestOnlinePlayers());
            case INT -> Commands.argument(spec.name(), IntegerArgumentType.integer(spec.min(), spec.max()));
            case WORD -> Commands.argument(spec.name(), StringArgumentType.word());
            case GREEDY -> Commands.argument(spec.name(), StringArgumentType.greedyString());
        };
    }

    private static int executeFromBrigadier(
            CommandContext<CommandSourceStack> ctx,
            CustomCommandConfig.CustomCommandDef def,
            List<CustomCommandValidator.ArgSpec> specs
    ) {
        CommandSourceStack source = ctx.getSource();
        List<String> rawArgs = new ArrayList<>();
        for (CustomCommandValidator.ArgSpec spec : specs) {
            if (spec.type() == CustomCommandValidator.ArgType.INT) {
                rawArgs.add(String.valueOf(IntegerArgumentType.getInteger(ctx, spec.name())));
            } else {
                rawArgs.add(StringArgumentType.getString(ctx, spec.name()));
            }
        }
        return executeCommand(source, def.name(), specs, rawArgs);
    }

    public static int executeCommand(
            CommandSourceStack source,
            String commandName,
            List<CustomCommandValidator.ArgSpec> specs,
            List<String> rawArgs
    ) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        CustomCommandConfig.Snapshot snapshot = CustomCommandConfig.get();
        CustomCommandConfig.CustomCommandDef def = snapshot.commands().get(commandName);
        if (!snapshot.enabled() || def == null || !def.enabled()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.customCmdDisabled(), Map.of("command", commandName))));
            return 0;
        }

        ServerPlayer player = source.getPlayer();
        if (player != null && !EssentialsPermissions.hasCustomCommandAccess(player, def.permission())) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.customCmdNoPermission(), Map.of("command", def.name()))));
            return 0;
        }

        if (player != null && def.blockInBattle() && OptionalMods.isPixelmonPresent()) {
            boolean bypassBattle = EssentialsPermissions.hasBypass(player, EssentialsPermissions.BYPASS_INBATTLE);
            try {
                boolean inBattle = PokemonHelper.isInBattle(player);
                if (!CustomCommandValidator.canBypassBattle(true, inBattle, bypassBattle)) {
                    CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, locale.teleportBlockedBattle()));
                    return 0;
                }
            } catch (Throwable ex) {
                LOGGER.warn("[RareCandyEssentials] Battle check failed for custom command '{}': {}", def.name(), ex.getMessage());
            }
        }

        if (player != null && def.cooldownSeconds() > 0L
                && !EssentialsPermissions.hasBypass(player, EssentialsPermissions.CUSTOM_COOLDOWN_BYPASS)) {
            long remMs = getRemainingCooldownMillis(player.getUUID(), def.name(), System.currentTimeMillis());
            if (remMs > 0L) {
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(
                        locale.customCmdCooldown(),
                        Map.of("command", def.name(), "remaining", TimeUtil.formatDuration(remMs))
                )));
                return 0;
            }
        }

        MinecraftServer server = source.getServer();
        List<String> sanitizedArgs = new ArrayList<>();
        for (int i = 0; i < specs.size(); i++) {
            CustomCommandValidator.ArgSpec spec = specs.get(i);
            String raw = i < rawArgs.size() ? rawArgs.get(i) : "";
            CustomCommandValidator.ValidationResult validation =
                    CustomCommandValidator.validateArg(spec, raw, def.allowSelectors());
            if (!validation.valid()) {
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                        LocaleConfig.render(locale.customCmdInvalidArg(), Map.of("reason", validation.error()))));
                return 0;
            }
            if (spec.type() == CustomCommandValidator.ArgType.PLAYER) {
                PlayerLookupService.LookupResult lookup = PlayerLookupService.resolveOnlineOnly(server, validation.sanitizedValue());
                if (lookup.isAmbiguous()) {
                    CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(
                            locale.player_lookup_ambiguous(),
                            Map.of("input", validation.sanitizedValue(),
                                    "matches", PlayerLookupService.formatMatches(lookup.ambiguousMatches()))
                    )));
                    return 0;
                }
                if (!lookup.isOnline()) {
                    String msg = lookup.isNeverJoined()
                            ? LocaleConfig.render(locale.player_never_joined(), Map.of("player", validation.sanitizedValue()))
                            : LocaleConfig.render(locale.unknownPlayer(), Map.of("player", lookup.name()));
                    CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, msg));
                    return 0;
                }
                sanitizedArgs.add(lookup.name());
            } else {
                sanitizedArgs.add(validation.sanitizedValue());
            }
        }

        boolean shouldCharge = player != null
                && def.hasCost()
                && !EssentialsPermissions.hasBypass(player, EssentialsPermissions.CUSTOM_COST_BYPASS);
        if (shouldCharge) {
            boolean ok;
            try {
                ok = EconomyHelper.withdraw(player.getUUID(), def.currency(), def.cost());
            } catch (Exception ex) {
                LOGGER.error("[RareCandyEssentials] Cost withdraw error on custom command '{}': {}", def.name(), ex.getMessage());
                ok = false;
            }
            if (!ok) {
                String formatted = safeFormatMoney(def.currency(), def.cost());
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(
                        locale.commandCostInsufficient(),
                        Map.of("amount", formatted, "command", def.name())
                )));
                return 0;
            }
        }

        int depth = RECURSION_DEPTH.get();
        if (depth >= MAX_RECURSION_DEPTH) {
            if (shouldCharge) {
                refundSafely(player, def);
            }
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cCustom command recursion limit reached."));
            return 0;
        }

        String actorName = player != null ? player.getGameProfile().getName() : "Console";
        UUID actorUuid = player != null ? player.getUUID() : new UUID(0L, 0L);
        String worldId = source.getLevel() != null ? source.getLevel().dimension().location().toString() : "minecraft:overworld";
        Vec3 pos = source.getPosition();
        CustomCommandValidator.ExecutionContext execCtx = new CustomCommandValidator.ExecutionContext(
                actorName, actorUuid, worldId,
                (int) Math.floor(pos.x), (int) Math.floor(pos.y), (int) Math.floor(pos.z),
                sanitizedArgs
        );

        RECURSION_DEPTH.set(depth + 1);
        try {
            for (String template : def.execute()) {
                String rendered = CustomCommandValidator.renderExecutionLine(template, execCtx);
                if (rendered.isBlank()) {
                    continue;
                }
                if (def.runAs() == CustomCommandConfig.RunAs.CONSOLE) {
                    CommandSourceStack consoleSource = server.createCommandSourceStack().withPermission(4);
                    if (def.forwardOutput()) {
                        CapturingCommandSource capture = new CapturingCommandSource();
                        consoleSource = new CommandSourceStack(
                                capture,
                                pos,
                                Vec2.ZERO,
                                source.getLevel(),
                                4,
                                "CustomCmd:" + def.name(),
                                net.minecraft.network.chat.Component.literal("CustomCmd"),
                                server,
                                null
                        );
                        server.getCommands().performPrefixedCommand(consoleSource, rendered);
                        for (String line : capture.snapshotLines()) {
                            CommandHelper.sendSuccess(source, line);
                        }
                    } else {
                        server.getCommands().performPrefixedCommand(consoleSource.withSuppressedOutput(), rendered);
                    }
                    if (snapshot.auditConsoleExecutions()) {
                        LOGGER.info("[RareCandyEssentials] Custom command '/{}' by {} executed as CONSOLE: /{}",
                                def.name(), actorName, rendered);
                    }
                } else {
                    server.getCommands().performPrefixedCommand(source, rendered);
                }
            }
        } catch (Exception ex) {
            LOGGER.error("[RareCandyEssentials] Custom command '/{}' failed for {}: {}", def.name(), actorName, ex.getMessage(), ex);
            if (shouldCharge) {
                refundSafely(player, def);
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(
                        locale.customCmdRefunded(),
                        Map.of("amount", safeFormatMoney(def.currency(), def.cost()), "command", def.name())
                )));
            } else {
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cFailed executing custom command '/" + def.name() + "'."));
            }
            return 0;
        } finally {
            RECURSION_DEPTH.set(depth);
        }

        if (player != null && def.cooldownSeconds() > 0L
                && !EssentialsPermissions.hasBypass(player, EssentialsPermissions.CUSTOM_COOLDOWN_BYPASS)) {
            setCooldown(player.getUUID(), def.name(), System.currentTimeMillis() + (def.cooldownSeconds() * 1000L));
        }
        if (!def.successMessage().isBlank()) {
            CommandHelper.sendSuccess(source, def.successMessage());
        }
        return 1;
    }

    public static long getRemainingCooldownMillis(UUID uuid, String commandName, long nowMs) {
        if (uuid == null || commandName == null) {
            return 0L;
        }
        Long expires = COOLDOWNS.get(cooldownKey(uuid, commandName));
        if (expires == null || nowMs >= expires) {
            return 0L;
        }
        return expires - nowMs;
    }

    public static void setCooldown(UUID uuid, String commandName, long expiresAtMs) {
        if (uuid != null && commandName != null) {
            COOLDOWNS.put(cooldownKey(uuid, commandName), expiresAtMs);
        }
    }

    private static String cooldownKey(UUID uuid, String commandName) {
        return uuid + ":" + commandName.trim().toLowerCase(Locale.ROOT);
    }

    private static void refundSafely(ServerPlayer player, CustomCommandConfig.CustomCommandDef def) {
        if (player == null || !def.hasCost()) {
            return;
        }
        try {
            EconomyHelper.deposit(player.getUUID(), def.currency(), def.cost());
        } catch (Exception refundEx) {
            LOGGER.error("[RareCandyEssentials] Failed refunding {} {} for custom command '/{}' to {}: {}",
                    def.cost(), def.currency(), def.name(), player.getGameProfile().getName(), refundEx.getMessage());
        }
    }

    private static String safeFormatMoney(String currency, BigDecimal amount) {
        try {
            String f = EconomyHelper.format(currency, amount);
            if (f != null && !f.isBlank()) {
                return f;
            }
        } catch (Exception ex) {
            return amount.stripTrailingZeros().toPlainString() + " " + currency;
        }
        return amount.stripTrailingZeros().toPlainString() + " " + currency;
    }

    public static void unloadPlayer(UUID uuid) {
        if (uuid == null) {
            return;
        }
        String prefix = uuid + ":";
        COOLDOWNS.keySet().removeIf(key -> key.startsWith(prefix));
    }

    public static void clearAll() {
        COOLDOWNS.clear();
        REGISTERED_ROOTS.clear();
    }
}
