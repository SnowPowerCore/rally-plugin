package com.rally.plugin.ui.render;

import com.rally.core.model.MarkerKind;
import com.rally.core.model.RaceDefinition;
import com.rally.plugin.ui.InventoryRenderer;
import com.rally.plugin.ui.RaceEditorHolder;
import com.rally.plugin.ui.RaceUiService;
import com.rally.plugin.ui.UiComponents;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/**
 * Race Misc content: start/finish handout items rebuilt from the race's
 * configured block material, plus a 'Checkpoint N' row per configured index.
 */
@Singleton
public final class MiscRenderer implements InventoryRenderer {

    public static final String INVENTORY_ID = "rally_misc";

    private final UiComponents ui;
    private final com.rally.plugin.runtime.Messages messages;

    @Inject
    public MiscRenderer(UiComponents ui, com.rally.plugin.runtime.Messages messages) {
        this.ui = ui;
        this.messages = messages;
    }

    @Override
    public String inventoryId() {
        return INVENTORY_ID;
    }

    @Override
    public void render(Player player, Inventory inventory, RaceDefinition race, RaceEditorHolder holder) {
        // Row 1: each marker paired with its block-type picker, groups separated.
        ui.buildMarkerItem(race, MarkerKind.START, 0)
            .ifPresent(stack -> inventory.setItem(1, stack));
        ui.buildMarkerItem(race, MarkerKind.FINISH, 0)
            .ifPresent(stack -> inventory.setItem(4, stack));

        // Rows 2+: one 'Checkpoint N' item per configured index.
        int baseSlot = 10;
        int limit = inventory.getSize() - 9;
        for (int index = 0; index < race.checkpointCount(); index++) {
            final int slot = baseSlot + index;
            if (slot >= limit) {
                break;
            }
            ui.buildMarkerItem(race, MarkerKind.CHECKPOINT, index)
                .ifPresent(stamped -> inventory.setItem(slot, stamped));
        }

        ItemStack leaderboard = ui.firstByReference(inventory, "rally:ui/leaderboard");
        if (leaderboard != null) {
            ui.rename(leaderboard, messages.text(
                race.isLeaderboardEnabled() ? "leaderboard_state_on" : "leaderboard_state_off",
                "{race}", race.name()));
        }
    }
}

