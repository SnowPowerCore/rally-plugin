package com.rally.plugin.runtime;

import com.google.gson.JsonObject;
import com.rally.core.RallyConstants;
import com.rally.infrastructure.parse.ColorCodes;
import com.rally.infrastructure.storage.JsonStore;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.inject.Singleton;
import net.kyori.adventure.text.Component;

import java.nio.file.Path;

/**
 * Player-facing strings from {@code messages.json}. Placeholders are
 * substituted by callers through {@link #format(String, String...)}.
 */
@Singleton
public final class Messages {

    private final Path file;
    private final JsonStore json;
    private JsonObject root = new JsonObject();

    @Inject
    public Messages(@Named("dataFolder") Path dataFolder, JsonStore json) {
        this.file = dataFolder.resolve(RallyConstants.MESSAGES_FILE_NAME);
        this.json = json;
        // Does not write when missing — bootstrap seeds defaults first.
        this.root = json.loadOrDefault(file, JsonObject.class, JsonObject::new);
    }

    public String raw(String key) {
        if (root.has(key)) {
            return root.get(key).getAsString();
        }
        return "&cMissing message: " + key;
    }

    public boolean has(String key) {
        return root.has(key);
    }

    public Component format(String key, String... placeholders) {
        return ColorCodes.component(text(key, placeholders));
    }

    /** Legacy '&'-coded text with placeholders substituted. */
    public String text(String key, String... placeholders) {
        String message = raw(key);
        for (int i = 0; i + 1 < placeholders.length; i += 2) {
            message = message.replace(placeholders[i], placeholders[i + 1]);
        }
        return message;
    }

    public void reload() {
        this.root = json.loadOrDefault(file, JsonObject.class, JsonObject::new);
    }
}
