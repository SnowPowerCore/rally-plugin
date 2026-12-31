package com.rally.plugin.ui;

import com.rally.core.RallyConstants;
import com.rally.core.model.MarkerKind;
import com.rally.core.model.RaceDefinition;
import com.rally.infrastructure.parse.ColorCodes;
import com.rally.plugin.runtime.Messages;
import com.rally.plugin.runtime.place.MarkerCodec;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.Locale;
import java.util.Optional;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/**
 * Shared inventory building blocks (omega-racing's UiComponents pattern): helpers every renderer
 * reuses so formatting and PDC stamping are written exactly once.
 */
@Singleton
public final class UiComponents {

    private final Messages messages;

    @Inject
    public UiComponents(Messages messages) {
        this.messages = messages;
    }

    /** First inventory item whose referenceId matches, else null. */
    public ItemStack firstByReference(Inventory inventory, String referenceId) {
        for (int i = 0; i < inventory.getSize(); i++) {
            ItemStack item = inventory.getItem(i);
            if (item == null || !item.hasItemMeta()) {
                continue;
            }
            String value =
                    item.getItemMeta()
                            .getPersistentDataContainer()
                            .get(
                                    RallyConstants.key(RallyConstants.ITEM_REFERENCE_PDC_KEY),
                                    PersistentDataType.STRING);
            if (referenceId.equals(value)) {
                return item;
            }
        }
        return null;
    }

    public void rename(ItemStack stack, String legacyText) {
        stack.editMeta(meta -> meta.displayName(ColorCodes.component(legacyText)));
    }

    /** Display label for a marker handout ("Checkpoint N" / start / finish). */
    public String markerLabel(Messages.Localized loc, MarkerKind kind, int index) {
        return kind == MarkerKind.CHECKPOINT
                ? loc.text("checkpoint_item_name", "{index}", String.valueOf(index + 1))
                : loc.text(kind == MarkerKind.START ? "marker_start_label" : "marker_finish_label");
    }

    /** Handout item for one marker line, built from the race's block material. */
    public Optional<ItemStack> buildMarkerItem(
            Player player, RaceDefinition race, MarkerKind kind, int index) {
        Material material =
                com.rally.infrastructure.parse.Materials.material(race.markerMaterial(kind))
                        .orElse(null);
        if (material == null) {
            return Optional.empty();
        }
        Messages.Localized loc = messages.forPlayer(player);
        ItemStack item = new ItemStack(material);
        item.editMeta(meta -> {
            meta.displayName(ColorCodes.component(markerLabel(loc, kind, index)));
            meta.lore(
                    java.util.List.of(
                            ColorCodes.component(
                                    loc.text("marker_item_lore", "{race}", race.name()))));
            MarkerCodec.stampItem(meta, race.id(), kind, index);
            meta.getPersistentDataContainer()
                    .set(
                            RallyConstants.key(RallyConstants.EDITOR_ACTION_PDC_KEY),
                            PersistentDataType.STRING,
                            "give_marker");
        });
        return Optional.of(item);
    }

    /** "Golden Block" style material name for display. */
    public String prettyMaterial(Material material) {
        return prettyEnum(material.name());
    }

    /** {@code ACACIA_BOAT} → {@code Acacia Boat}; shared by materials and entity types. */
    public String prettyEnum(String raw) {
        String[] parts = raw.toLowerCase(Locale.ROOT).split("_");
        StringBuilder out = new StringBuilder();
        for (String part : parts) {
            if (!part.isEmpty()) {
                if (out.length() > 0) {
                    out.append(' ');
                }
                out.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
            }
        }
        return out.toString();
    }
}
