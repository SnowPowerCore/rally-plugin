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
import java.util.Comparator;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/**
 * Paginated list of every vehicle type a race may allow. Animals appear as their spawn egg, boats
 * and minecarts as themselves; clicking a type adds it to the race (the /rally vehicle add flow,
 * inventory edition).
 */
@Singleton
public final class VehicleTypesRenderer implements InventoryRenderer {

    public static final String INVENTORY_ID = "rally_vehicle_types";

    private final UiComponents ui;
    private final Messages messages;

    @Inject
    public VehicleTypesRenderer(UiComponents ui, Messages messages) {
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
        List<EntityType> types = new ArrayList<>();
        for (EntityType type : EntityType.values()) {
            if (pickableVehicleType(type)) {
                types.add(type);
            }
        }
        types.sort(Comparator.comparing(Enum::name));

        List<ItemStack> icons = new ArrayList<>();
        for (EntityType type : types) {
            icons.add(typeCard(loc, type));
        }
        RacersRenderer.paginate(ui, loc, inventory, icons, holder);
    }

    /** Vehicle candidates: everything with a spawn egg (living), plus boats and minecarts. */
    public static boolean pickableVehicleType(EntityType type) {
        String name = type.name();
        return Material.matchMaterial(name + "_SPAWN_EGG") != null
                || name.contains("BOAT")
                || name.contains("MINECART");
    }

    /** Spawn egg for living types, the matching item for minecarts, oak boat for boats. */
    public static Material iconFor(String entityName) {
        Material egg = Material.matchMaterial(entityName + "_SPAWN_EGG");
        if (egg != null && egg.isItem()) {
            return egg;
        }
        Material exact = Material.matchMaterial(entityName);
        if (exact != null && exact.isItem()) {
            return exact;
        }
        return entityName.endsWith("BOAT") ? Material.OAK_BOAT : Material.SADDLE;
    }

    private ItemStack typeCard(Messages.Localized loc, EntityType type) {
        ItemStack card = new ItemStack(iconFor(type.name()));
        card.editMeta(meta -> {
            ui.rename(card, "&f" + ui.prettyEnum(type.name()));
            meta.lore(
                    List.of(
                            com.rally.infrastructure.parse.ColorCodes.component(
                                    loc.text("vehicle_types_entry"))));
            meta.getPersistentDataContainer()
                    .set(
                            RallyConstants.key(RallyConstants.EDITOR_ACTION_PDC_KEY),
                            PersistentDataType.STRING,
                            "add_vehicle");
            meta.getPersistentDataContainer()
                    .set(
                            RallyConstants.key(RallyConstants.VEHICLE_TYPE_PDC_KEY),
                            PersistentDataType.STRING,
                            type.name());
        });
        return card;
    }
}
