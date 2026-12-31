package com.rally.plugin.runtime;

import com.google.gson.JsonObject;
import com.rally.core.RallyConstants;
import com.rally.infrastructure.storage.JsonStore;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.inject.Singleton;
import java.nio.file.Path;

/**
 * Plugin settings from {@code settings.json}. Every tunable lives here; gameplay code reads typed
 * getters, missing keys fall back to defaults.
 */
@Singleton
public final class Settings {

    private final Path file;
    private final JsonStore json;
    private JsonObject root = new JsonObject();

    @Inject
    public Settings(@Named("dataFolder") Path dataFolder, JsonStore json) {
        this.file = dataFolder.resolve(RallyConstants.SETTINGS_FILE_NAME);
        this.json = json;
        // Does not write when missing — bootstrap seeds defaults first.
        this.root = json.loadOrDefault(file, JsonObject.class, JsonObject::new);
    }

    public int updatePeriodTicks() {
        return clamp(
                root.has("updatePeriodTicks") ? root.get("updatePeriodTicks").getAsInt() : 10,
                2,
                100);
    }

    public int activeRunsFlushSeconds() {
        return clamp(
                root.has("activeRunsFlushSeconds")
                        ? root.get("activeRunsFlushSeconds").getAsInt()
                        : 30,
                5,
                600);
    }

    /** Rate at which lit checkpoint beams are re-sent (client chunk reloads drop them). */
    public int beaconRefreshPeriodTicks() {
        return clamp(
                root.has("beaconRefreshPeriodTicks")
                        ? root.get("beaconRefreshPeriodTicks").getAsInt()
                        : 20,
                4,
                200);
    }

    /** How long a chat prompt listens before it auto-cancels (omega pattern). */
    public int promptTimeoutTicks() {
        return clamp(
                root.has("promptTimeoutTicks") ? root.get("promptTimeoutTicks").getAsInt() : 600,
                40,
                2400);
    }

    /** Checkpoint tick slots shown on a racer's sidebar line (sliding window). */
    public int scoreboardTickSlots() {
        return clamp(
                root.has("scoreboardTickSlots") ? root.get("scoreboardTickSlots").getAsInt() : 4,
                2,
                10);
    }

    public void reload() {
        this.root = json.loadOrDefault(file, JsonObject.class, JsonObject::new);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
