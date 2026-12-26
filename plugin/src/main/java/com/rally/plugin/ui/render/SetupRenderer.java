package com.rally.plugin.ui.render;

import com.rally.core.model.RaceDefinition;
import com.rally.plugin.ui.InventoryRenderer;
import com.rally.plugin.ui.RaceEditorHolder;
import com.rally.plugin.ui.RaceUiService;
import com.rally.plugin.ui.UiComponents;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/** Stage switch button: label and dye reflect the current stage. */
@Singleton
public final class SetupRenderer implements InventoryRenderer {

    public static final String INVENTORY_ID = "rally_setup";

    private final UiComponents ui;
    private final com.rally.plugin.runtime.Messages messages;

    @Inject
    public SetupRenderer(UiComponents ui, com.rally.plugin.runtime.Messages messages) {
        this.ui = ui;
        this.messages = messages;
    }

    @Override
    public String inventoryId() {
        return INVENTORY_ID;
    }

    @Override
    public void render(Player player, Inventory inventory, RaceDefinition race, RaceEditorHolder holder) {
        ItemStack stage = ui.firstByReference(inventory, "rally:ui/stage");
        if (stage != null) {
            String labelKey = switch (race.stage()) {
                case SETUP -> "stage_action_ready";
                case READY -> "stage_action_start";
                case RUNNING -> "stage_action_stop";
                case PAUSED -> "stage_action_resume";
                case ENDED -> "stage_action_setup";
            };
            ui.rename(stage, messages.text(labelKey, "{stage}", race.stage().name()));
            stage.setType(Material.matchMaterial(switch (race.stage()) {
                case SETUP -> "LIME_DYE";
                case READY -> "GREEN_WOOL";
                case RUNNING -> "RED_WOOL";
                case PAUSED -> "ORANGE_WOOL";
                case ENDED -> "GRAY_DYE";
            }));
        }

        ItemStack beacon = ui.firstByReference(inventory, "rally:ui/beacon_color");
        if (beacon != null) {
            ui.rename(beacon, messages.text("beacon_color_label",
                "{color}", messages.text("beacon_color_" + race.beaconColor().name().toLowerCase(java.util.Locale.ROOT))));
        }
    }
}

