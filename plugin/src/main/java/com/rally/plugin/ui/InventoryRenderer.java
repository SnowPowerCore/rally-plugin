package com.rally.plugin.ui;

import com.rally.core.model.RaceDefinition;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

/**
 * One dynamic renderer per editor inventory, registered by layout id
 * (omega-racing's InventoryRenderer pattern): the UI service only opens the
 * inventory from its JSON layout and dispatches to the renderer; adding a
 * screen means adding a class and one Multibinder line — no switch to edit.
 */
public interface InventoryRenderer {

    String inventoryId();

    void render(Player player, Inventory inventory, RaceDefinition race, RaceEditorHolder holder);
}
