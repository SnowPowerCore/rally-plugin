package com.rally.plugin.ui;

import com.rally.core.model.RaceDefinition;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

import java.util.Map;

/**
 * One dynamic renderer per editor inventory, registered by layout id
 * (omega-racing's InventoryRenderer pattern): the UI service only opens the
 * inventory from its JSON layout and dispatches to the renderer; adding a
 * screen means adding a class and one Multibinder line — no switch to edit.
 */
public interface InventoryRenderer {

    String inventoryId();

    /** Default: register self under {@link #inventoryId()}. Override to claim several ids. */
    default void register(Map<String, InventoryRenderer> registry) {
        registry.put(inventoryId(), this);
    }

    void render(Player player, Inventory inventory, RaceDefinition race, RaceEditorHolder holder);
}
