package com.rally.plugin.ui.render;

import com.rally.core.RallyConstants;
import com.rally.core.model.RaceDefinition;
import com.rally.plugin.runtime.Messages;
import com.rally.plugin.ui.InventoryRenderer;
import com.rally.plugin.ui.RaceEditorHolder;
import com.rally.plugin.ui.UiComponents;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/**
 * The race's currently allowed vehicles, one card per type (same icons as the type picker);
 * clicking a card removes it — the /rally vehicle remove flow, inventory edition.
 */
@Singleton
public final class VehiclesRenderer implements InventoryRenderer {

    public static final String INVENTORY_ID = "rally_vehicles";

    private final UiComponents ui;
    private final Messages messages;

    @Inject
    public VehiclesRenderer(UiComponents ui, Messages messages) {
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
        List<ItemStack> cards = new ArrayList<>();
        for (String type : race.vehicles()) {
            ItemStack card = new ItemStack(VehicleTypesRenderer.iconFor(type));
            card.editMeta(meta -> {
                ui.rename(card, "&f" + ui.prettyEnum(type));
                meta.lore(
                        List.of(
                                com.rally.infrastructure.parse.ColorCodes.component(
                                        loc.text(
                                                "vehicles_ui_entry",
                                                "{type}",
                                                ui.prettyEnum(type)))));
                meta.getPersistentDataContainer()
                        .set(
                                RallyConstants.key(RallyConstants.EDITOR_ACTION_PDC_KEY),
                                PersistentDataType.STRING,
                                "remove_vehicle");
                meta.getPersistentDataContainer()
                        .set(
                                RallyConstants.key(RallyConstants.VEHICLE_TYPE_PDC_KEY),
                                PersistentDataType.STRING,
                                type);
            });
            cards.add(card);
        }
        RacersRenderer.paginate(ui, loc, inventory, cards, holder);
    }
}
