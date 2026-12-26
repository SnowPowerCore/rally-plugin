package com.rally.infrastructure.inv;

import com.google.gson.reflect.TypeToken;
import com.rally.core.RallyConstants;
import com.rally.infrastructure.storage.JsonStore;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.inject.Singleton;

import java.lang.reflect.Type;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Logger;

/**
 * Loads inventory layouts from {@code invs.json} (inv-holder compatible
 * schema). Layouts define furniture; data rows are rendered at runtime.
 */
@Singleton
public final class InventoryLoader {

    private static final Type LIST_TYPE = new TypeToken<List<InventoryDefinition>>() {
    }.getType();

    private final Map<String, InventoryDefinition> byId = new LinkedHashMap<>();
    private final JsonStore json;
    private final Logger logger;
    private final Path file;

    @Inject
    public InventoryLoader(@Named("dataFolder") Path dataFolder, JsonStore json, Logger logger) {
        this.file = dataFolder.resolve(RallyConstants.INVS_FILE_NAME);
        this.json = json;
        this.logger = logger;
        reload();
    }

    /** (Re)loads layouts from the configured inventories file. */
    public void reload() {
        loadFile(file);
    }

    public void loadFile(Path file) {
        byId.clear();
        List<InventoryDefinition> loaded = json.loadOrDefault(file, LIST_TYPE, ArrayList::new);
        for (InventoryDefinition def : loaded) {
            if (def.id() == null || def.id().isBlank()) {
                logger.warning("Inventory definition without id; skipped");
                continue;
            }
            byId.put(def.id(), def);
        }
        logger.info("Loaded " + byId.size() + " inventory layouts from invs.json");
    }

    public Optional<InventoryDefinition> get(String id) {
        return Optional.ofNullable(byId.get(id));
    }
}
