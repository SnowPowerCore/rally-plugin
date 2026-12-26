package com.rally.infrastructure.parse;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

/**
 * Legacy '&'-code strings (used throughout the JSON configs) to Adventure
 * components. One conversion path so no call site re-implements it.
 */
public final class ColorCodes {

    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();

    private ColorCodes() {
    }

    public static Component component(String legacyText) {
        if (legacyText == null || legacyText.isEmpty()) {
            return Component.empty();
        }
        return LEGACY.deserialize(legacyText);
    }

    public static String plain(String legacyText) {
        if (legacyText == null || legacyText.isEmpty()) {
            return "";
        }
        return legacyText.replaceAll("&[0-9a-fk-orx]", "");
    }
}
