package com.rally.plugin.ui.render;

import com.rally.core.RallyConstants;
import com.rally.core.model.BeaconColor;
import com.rally.core.model.RaceDefinition;
import com.rally.plugin.runtime.Messages;
import com.rally.plugin.ui.InventoryRenderer;
import com.rally.plugin.ui.RaceEditorHolder;
import com.rally.plugin.ui.UiComponents;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.Locale;
import java.util.Optional;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/**
 * Beacon color picker: the layout holds one JSON item per selectable color; this renderer only
 * labels the current selection. Adding a color would need client beam support first — the test
 * instance beam has exactly three statuses, so the picker is fixed at three entries.
 */
@Singleton
public final class BeaconColorRenderer implements InventoryRenderer {

    public static final String INVENTORY_ID = "rally_beacon_color";

    private final UiComponents ui;
    private final com.rally.plugin.runtime.Messages messages;

    @Inject
    public BeaconColorRenderer(UiComponents ui, com.rally.plugin.runtime.Messages messages) {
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
        BeaconColor current = race.beaconColor();
        var loc = messages.forPlayer(player);
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            ItemStack item = inventory.getItem(slot);
            BeaconColor color = colorOf(item);
            if (color != null) {
                ui.rename(
                        item,
                        loc.text(
                                color == current
                                        ? "beacon_color_entry_selected"
                                        : "beacon_color_entry",
                                "{color}",
                                colorLabel(loc, color)));
            }
        }
    }

    private BeaconColor colorOf(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return null;
        }
        String raw =
                Optional.ofNullable(item.getItemMeta())
                        .map(meta ->
                                meta.getPersistentDataContainer()
                                        .get(
                                                RallyConstants.key(
                                                        RallyConstants.BEACON_COLOR_PDC_KEY),
                                                PersistentDataType.STRING))
                        .orElse(null);
        if (raw == null) {
            return null;
        }
        try {
            return BeaconColor.valueOf(raw);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private String colorLabel(Messages.Localized loc, BeaconColor color) {
        return loc.text("beacon_color_" + color.name().toLowerCase(Locale.ROOT));
    }
}
