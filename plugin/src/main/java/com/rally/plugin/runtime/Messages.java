package com.rally.plugin.runtime;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.rally.core.RallyConstants;
import com.rally.core.model.MarkerKind;
import com.rally.core.model.RaceStage;
import com.rally.infrastructure.parse.ColorCodes;
import com.rally.infrastructure.storage.JsonStore;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.inject.Singleton;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

/**
 * Player-facing strings from {@code messages.json}, localized per player. The JSON root holds the
 * English strings; an optional {@code locales} object holds per-language overrides ({@code
 * {"locales": {"ru": {...}}}}). Resolution: the player's client language if a matching locale
 * exists, English otherwise — the fallback for every unsupported or missing case.
 */
@Singleton
public final class Messages {

    /** Optional per-language section key inside messages.json. */
    private static final String LOCALES_KEY = "locales";

    private final Path file;
    private final JsonStore json;
    private JsonObject root = new JsonObject();
    private final Map<String, Map<String, String>> locales = new LinkedHashMap<>();

    @Inject
    public Messages(@Named("dataFolder") Path dataFolder, JsonStore json) {
        this.file = dataFolder.resolve(RallyConstants.MESSAGES_FILE_NAME);
        this.json = json;
        // Does not write when missing — bootstrap seeds defaults first.
        this.root = json.loadOrDefault(file, JsonObject.class, JsonObject::new);
        loadLocales();
    }

    /** Best available locale code for a player's client language; English fallback. */
    public String localeOf(Player player) {
        if (locales.isEmpty()) {
            return "en";
        }
        java.util.Locale client = player.locale();
        if (client == null) {
            return "en";
        }
        String language = client.getLanguage().toLowerCase(Locale.ROOT);
        if (locales.containsKey(language)) {
            return language;
        }
        // Region-qualified key like ru_ru before the plain fallback.
        String region = client.getCountry().toLowerCase(Locale.ROOT);
        if (!region.isEmpty() && locales.containsKey(language + "_" + region)) {
            return language + "_" + region;
        }
        return "en";
    }

    /**
     * Localized view bound to one player's locale: same API shape as the English accessors, so call
     * sites swap the receiver and gain l10n.
     */
    public final class Localized {

        private final String locale;

        private Localized(String locale) {
            this.locale = locale;
        }

        public String locale() {
            return locale;
        }

        public Component format(String key, String... placeholders) {
            return ColorCodes.component(text(key, placeholders));
        }

        public String text(String key, String... placeholders) {
            return Messages.this.resolve(locale, key, placeholders);
        }

        /** Localized lifecycle-stage name, or the raw enum name as fallback. */
        public String stage(RaceStage stage) {
            return Messages.this.stage(locale, stage);
        }

        /** Localized marker-kind name ("start"/"финиш"), or the raw enum name. */
        public String kind(MarkerKind kind) {
            return Messages.this.kind(locale, kind);
        }

        public boolean has(String key) {
            return root.has(key) || lookup(locale, key) != null;
        }
    }

    public Localized forPlayer(Player player) {
        return new Localized(localeOf(player));
    }

    /** English view for contexts without a player (console, fallbacks). */
    public Localized english() {
        return new Localized("en");
    }

    public String raw(String key) {
        if (root.has(key) && root.get(key).isJsonPrimitive()) {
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
        return resolve("en", key, placeholders);
    }

    /** Localized text: locale override → English root → missing-message marker. */
    private String resolve(String locale, String key, String... placeholders) {
        String localized = lookup(locale, key);
        String message = localized != null ? localized : raw(key);
        for (int i = 0; i + 1 < placeholders.length; i += 2) {
            message = message.replace(placeholders[i], placeholders[i + 1]);
        }
        return message;
    }

    /** Localized lifecycle-stage name, or the raw enum name as fallback. */
    public String stage(String locale, RaceStage stage) {
        String key = "stage_" + stage.name();
        String localized = lookup(locale, key);
        return localized != null ? localized : stage.name();
    }

    /** Localized marker-kind name, or the raw enum name as fallback. */
    public String kind(String locale, MarkerKind kind) {
        String key = "kind_" + kind.name();
        String localized = lookup(locale, key);
        return localized != null ? localized : kind.name();
    }

    public void reload() {
        this.root = json.loadOrDefault(file, JsonObject.class, JsonObject::new);
        loadLocales();
    }

    private void loadLocales() {
        locales.clear();
        if (!root.has(LOCALES_KEY) || !root.get(LOCALES_KEY).isJsonObject()) {
            return;
        }
        for (Map.Entry<String, JsonElement> entry :
                root.get(LOCALES_KEY).getAsJsonObject().entrySet()) {
            if (!entry.getValue().isJsonObject()) {
                continue;
            }
            Map<String, String> strings = new LinkedHashMap<>();
            for (Map.Entry<String, JsonElement> string :
                    entry.getValue().getAsJsonObject().entrySet()) {
                if (string.getValue().isJsonPrimitive()) {
                    strings.put(string.getKey(), string.getValue().getAsString());
                }
            }
            locales.put(entry.getKey().toLowerCase(Locale.ROOT), strings);
        }
    }

    private String lookup(String locale, String key) {
        if (locale == null) {
            return null;
        }
        Map<String, String> strings = locales.get(locale.toLowerCase(Locale.ROOT));
        return strings == null ? null : strings.get(key);
    }
}
