package com.rally.plugin.ui.render;

import com.rally.core.model.RaceDefinition;
import com.rally.plugin.ui.InventoryRenderer;
import com.rally.plugin.ui.RaceEditorHolder;
import com.rally.plugin.ui.UiComponents;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/** Current capture-area value in the number-adjust inventory. */
@Singleton
public final class CaptureAdjustRenderer implements InventoryRenderer {

    public static final String INVENTORY_ID = "rally_capture_adjust";

    private final UiComponents ui;
    private final com.rally.plugin.runtime.Messages messages;

    @Inject
    public CaptureAdjustRenderer(UiComponents ui, com.rally.plugin.runtime.Messages messages) {
        this.ui = ui;
        this.messages = messages;
    }

    @Override
    public String inventoryId() {
        return INVENTORY_ID;
    }

    @Override
    public void render(
            Player player, Inventory inventory, RaceDefinition race, RaceEditorHolder holder) {
        ItemStack current = ui.firstByReference(inventory, "rally:ui/num_current");
        if (current != null) {
            ui.rename(
                    current,
                    messages.forPlayer(player)
                            .text(
                                    "capture_area_current",
                                    "{count}",
                                    String.valueOf(race.captureAreaY())));
        }
    }
}
