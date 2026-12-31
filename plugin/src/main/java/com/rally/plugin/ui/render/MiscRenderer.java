package com.rally.plugin.ui.render;

import com.rally.core.model.MarkerKind;
import com.rally.core.model.RaceDefinition;
import com.rally.plugin.ui.InventoryRenderer;
import com.rally.plugin.ui.RaceEditorHolder;
import com.rally.plugin.ui.UiComponents;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/**
 * Race Misc content, grouped like the race flow: start pair shifted left (handout + block picker),
 * checkpoint block picker centered, finish pair shifted right (handout + block picker), then one
 * 'Checkpoint N' handout per configured index starting at the second row, filling every row except
 * the footer.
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
    public void render(
            Player player, Inventory inventory, RaceDefinition race, RaceEditorHolder holder) {
        var loc = messages.forPlayer(player);
        // Row 0: start pair on the left (handout 1, picker 2 from JSON),
        // checkpoint picker centered (4), finish pair on the right
        // (handout 6, picker 7 from JSON).
        ui.buildMarkerItem(player, race, MarkerKind.START, 0)
                .ifPresent(stack -> inventory.setItem(1, stack));
        ui.buildMarkerItem(player, race, MarkerKind.FINISH, 0)
                .ifPresent(stack -> inventory.setItem(6, stack));

        // Row 1 down to the row before the footer: one 'Checkpoint N'
        // handout per configured index, starting at the row's first slot.
        int baseSlot = 9;
        int limit = inventory.getSize() - 9;
        for (int index = 0; index < race.checkpointCount(); index++) {
            final int slot = baseSlot + index;
            if (slot >= limit) {
                break;
            }
            ui.buildMarkerItem(player, race, MarkerKind.CHECKPOINT, index)
                    .ifPresent(stamped -> inventory.setItem(slot, stamped));
        }

        ItemStack leaderboard = ui.firstByReference(inventory, "rally:ui/leaderboard");
        if (leaderboard != null) {
            ui.rename(
                    leaderboard,
                    loc.text(
                            race.isLeaderboardEnabled()
                                    ? "leaderboard_state_on"
                                    : "leaderboard_state_off",
                            "{race}",
                            race.name()));
        }
    }
}
