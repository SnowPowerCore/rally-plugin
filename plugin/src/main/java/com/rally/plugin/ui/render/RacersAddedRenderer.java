package com.rally.plugin.ui.render;

import com.rally.core.RallyConstants;
import com.rally.core.model.RaceDefinition;
import com.rally.plugin.ui.InventoryRenderer;
import com.rally.plugin.ui.RaceEditorHolder;
import com.rally.plugin.ui.UiComponents;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/** Read-only view of racers already added (click to remove). */
@Singleton
public final class RacersAddedRenderer implements InventoryRenderer {

    public static final String INVENTORY_ID = "rally_racers_added";

    private final UiComponents ui;
    private final com.rally.plugin.runtime.Messages messages;

    @Inject
    public RacersAddedRenderer(UiComponents ui, com.rally.plugin.runtime.Messages messages) {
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
        int slot = 0;
        int limit = inventory.getSize() - 9;
        for (var racer : race.racers()) {
            if (slot >= limit) {
                break;
            }
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            head.editMeta(meta -> {
                if (meta instanceof org.bukkit.inventory.meta.SkullMeta skull) {
                    skull.setOwningPlayer(Bukkit.getOfflinePlayer(racer.playerId()));
                }
                ui.rename(
                        head,
                        messages.forPlayer(player)
                                .text("racers_added_entry", "{player}", racer.name()));
                meta.getPersistentDataContainer()
                        .set(
                                RallyConstants.key(RallyConstants.EDITOR_ACTION_PDC_KEY),
                                PersistentDataType.STRING,
                                "toggle_racer");
                meta.getPersistentDataContainer()
                        .set(
                                RallyConstants.key(RallyConstants.RACER_UUID_PDC_KEY),
                                PersistentDataType.STRING,
                                racer.playerId().toString());
            });
            inventory.setItem(slot, head);
            slot++;
        }
    }
}
