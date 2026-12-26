package com.rally.infrastructure.parse;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.EntityType;

import java.util.Locale;
import java.util.Optional;

/**
 * Resolves Material and Enchantment names as written in JSON configs:
 * plain enum names ("DIAMOND_SWORD") or namespaced forms
 * ("minecraft:diamond_sword"). Keyed lookups only — no string switches in
 * call sites.
 */
public final class Materials {

    private Materials() {
    }

    public static Optional<Material> material(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        String name = raw.trim().toUpperCase(Locale.ROOT);
        int colon = name.indexOf(':');
        if (colon >= 0) {
            name = name.substring(colon + 1);
        }
        try {
            return Optional.of(Material.valueOf(name));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    public static Optional<Enchantment> enchant(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        String name = raw.trim().toLowerCase(Locale.ROOT);
        if (!name.contains(":")) {
            name = "minecraft:" + name;
        }
        NamespacedKey key = NamespacedKey.fromString(name);
        if (key == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(Enchantment.getByKey(key));
    }

    /** Resolves an EntityType name as written in configs ("PIG", "minecraft:pig"). */
    public static Optional<EntityType> entityType(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        String name = raw.trim().toUpperCase(Locale.ROOT);
        int colon = name.indexOf(':');
        if (colon >= 0) {
            name = name.substring(colon + 1);
        }
        try {
            return Optional.of(EntityType.valueOf(name));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
