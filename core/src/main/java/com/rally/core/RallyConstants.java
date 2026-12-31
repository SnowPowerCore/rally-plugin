package com.rally.core;

import java.util.Objects;
import org.bukkit.NamespacedKey;

/** Stable identifiers and file names for the rally plugin. */
public final class RallyConstants {

    private RallyConstants() {}

    public static final String NAMESPACE = "rally";

    public static final String ITEMS_FILE_NAME = "items.json";
    public static final String INVS_FILE_NAME = "invs.json";
    public static final String SETTINGS_FILE_NAME = "settings.json";
    public static final String MESSAGES_FILE_NAME = "messages.json";

    public static final String RACES_DIR_NAME = "races";
    public static final String RACE_DEFINITION_FILE_NAME = "race.json";
    public static final String RACE_RESULTS_FILE_NAME = "results.json";
    public static final String RACE_ACTIVE_FILE_NAME = "active.json";

    // Chunk PDC prefix for placed marker blocks: rally:marker.<lx>_<y>_<lz>
    public static final String MARKER_PDC_PREFIX = "marker.";

    // Item PDC keys for editor items: action + target racer.
    public static final String EDITOR_ACTION_PDC_KEY = "editor_action";
    public static final String RACER_UUID_PDC_KEY = "racer_uuid";
    public static final String ITEM_REFERENCE_PDC_KEY = "item_reference";
    public static final String BLOCK_KIND_PDC_KEY = "block_kind";
    public static final String BLOCK_MATERIAL_PDC_KEY = "block_material";

    /** Item PDC key for the beacon color a picker entry applies. */
    public static final String BEACON_COLOR_PDC_KEY = "beacon_color";

    /** Item PDC key for the vehicle type a picker entry applies to. */
    public static final String VEHICLE_TYPE_PDC_KEY = "vehicle_type";

    /** Item PDC key for generic editor navigation: target layout id. */
    public static final String EDITOR_LAYOUT_PDC_KEY = "editor_layout";

    public static NamespacedKey key(String path) {
        return Objects.requireNonNull(NamespacedKey.fromString(NAMESPACE + ":" + path));
    }

    public static NamespacedKey markerChunkKey(int localX, int y, int localZ) {
        return key(MARKER_PDC_PREFIX + localX + "_" + y + "_" + localZ);
    }
}
