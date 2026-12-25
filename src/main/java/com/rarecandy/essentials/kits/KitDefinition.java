package com.rarecandy.essentials.kits;

import com.rarecandy.essentials.storage.EssentialsDatabase;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;

public record KitDefinition(
        String id,
        String displayName,
        String category,
        String icon,
        int displayOrder,
        List<String> description,
        String permission,
        long cooldownSeconds,
        boolean oneTime,
        boolean firstJoin,
        BigDecimal cost,
        String currency,
        boolean requireInventorySpace,
        boolean dropOverflowItems,
        List<String> itemsRaw,
        List<String> commands,
        List<String> commandDescriptions,
        String createdBy,
        long updatedAtMs
) {
    public KitDefinition {
        id = normalizeId(id);
        displayName = (displayName == null || displayName.isBlank()) ? id : displayName;
        category = (category == null || category.isBlank()) ? "starter" : category.trim().toLowerCase(Locale.ROOT);
        icon = (icon == null || icon.isBlank()) ? "minecraft:chest" : icon.trim();
        description = description == null ? List.of() : List.copyOf(description);
        permission = (permission == null || permission.isBlank())
                ? "rarecandyessentials.kit." + id
                : permission.trim();
        cooldownSeconds = Math.max(0L, cooldownSeconds);
        cost = (cost == null || cost.compareTo(BigDecimal.ZERO) < 0) ? BigDecimal.ZERO : cost;
        currency = (currency == null || currency.isBlank()) ? "dollars" : currency.trim().toLowerCase(Locale.ROOT);
        itemsRaw = itemsRaw == null ? List.of() : List.copyOf(itemsRaw);
        commands = commands == null ? List.of() : List.copyOf(commands);
        commandDescriptions = commandDescriptions == null ? List.of() : List.copyOf(commandDescriptions);
        createdBy = (createdBy == null || createdBy.isBlank()) ? "Console" : createdBy.trim();
    }

    public static String normalizeId(String raw) {
        return raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
    }

    public boolean hasCost() {
        return cost.compareTo(BigDecimal.ZERO) > 0;
    }

    public EssentialsDatabase.KitRow toLegacyRow() {
        return new EssentialsDatabase.KitRow(
                id,
                cooldownSeconds,
                oneTime,
                firstJoin,
                "",
                createdBy,
                updatedAtMs
        );
    }

    public KitDefinition withCategory(String newCategory) {
        return new KitDefinition(
                id, displayName, newCategory, icon, displayOrder, description, permission,
                cooldownSeconds, oneTime, firstJoin, cost, currency, requireInventorySpace,
                dropOverflowItems, itemsRaw, commands, commandDescriptions, createdBy, System.currentTimeMillis()
        );
    }

    public KitDefinition withCooldownSeconds(long newCooldownSeconds) {
        return new KitDefinition(
                id, displayName, category, icon, displayOrder, description, permission,
                Math.max(0L, newCooldownSeconds), oneTime, firstJoin, cost, currency, requireInventorySpace,
                dropOverflowItems, itemsRaw, commands, commandDescriptions, createdBy, System.currentTimeMillis()
        );
    }

    public KitDefinition withCost(BigDecimal newCost, String newCurrency) {
        return new KitDefinition(
                id, displayName, category, icon, displayOrder, description, permission,
                cooldownSeconds, oneTime, firstJoin, newCost,
                (newCurrency == null || newCurrency.isBlank()) ? currency : newCurrency,
                requireInventorySpace, dropOverflowItems, itemsRaw, commands, commandDescriptions,
                createdBy, System.currentTimeMillis()
        );
    }

    public KitDefinition withOneTime(boolean newOneTime) {
        return new KitDefinition(
                id, displayName, category, icon, displayOrder, description, permission,
                cooldownSeconds, newOneTime, firstJoin, cost, currency, requireInventorySpace,
                dropOverflowItems, itemsRaw, commands, commandDescriptions, createdBy, System.currentTimeMillis()
        );
    }

    public KitDefinition withFirstJoin(boolean newFirstJoin) {
        return new KitDefinition(
                id, displayName, category, icon, displayOrder, description, permission,
                cooldownSeconds, oneTime, newFirstJoin, cost, currency, requireInventorySpace,
                dropOverflowItems, itemsRaw, commands, commandDescriptions, createdBy, System.currentTimeMillis()
        );
    }

    public KitDefinition withIcon(String newIcon) {
        return new KitDefinition(
                id, displayName, category, newIcon, displayOrder, description, permission,
                cooldownSeconds, oneTime, firstJoin, cost, currency, requireInventorySpace,
                dropOverflowItems, itemsRaw, commands, commandDescriptions, createdBy, System.currentTimeMillis()
        );
    }

    public KitDefinition withItems(List<String> newItems) {
        return new KitDefinition(
                id, displayName, category, icon, displayOrder, description, permission,
                cooldownSeconds, oneTime, firstJoin, cost, currency, requireInventorySpace,
                dropOverflowItems, newItems, commands, commandDescriptions, createdBy, System.currentTimeMillis()
        );
    }

    public KitDefinition withCommands(List<String> newCommands, List<String> newDescriptions) {
        return new KitDefinition(
                id, displayName, category, icon, displayOrder, description, permission,
                cooldownSeconds, oneTime, firstJoin, cost, currency, requireInventorySpace,
                dropOverflowItems, itemsRaw, newCommands, newDescriptions, createdBy, System.currentTimeMillis()
        );
    }
}
