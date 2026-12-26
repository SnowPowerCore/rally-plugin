package com.rally.plugin.ui;

import com.rally.core.RallyConstants;
import com.rally.core.model.MarkerKind;
import com.rally.core.model.RaceDefinition;
import com.rally.infrastructure.parse.ColorCodes;
import com.rally.plugin.runtime.Messages;
import com.rally.plugin.runtime.place.MarkerCodec;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.Locale;
import java.util.Optional;

/**
 * Shared inventory building blocks (omega-racing's UiComponents pattern):
 * helpers every renderer reuses so formatting and PDC stamping are written
 * exactly once.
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
            String value = item.getItemMeta().getPersistentDataContainer()
                .get(RallyConstants.key(RallyConstants.ITEM_REFERENCE_PDC_KEY), PersistentDataType.STRING);
            if (referenceId.equals(value)) {
                return item;
            }
        }
        return null;
    }

    public void rename(ItemStack stack, String legacyText) {
        stack.editMeta(meta -> meta.displayName(ColorCodes.component(legacyText)));
    }

    public void stampEditorAction(ItemStack stack, String action) {
        stack.editMeta(meta -> meta.getPersistentDataContainer().set(
            RallyConstants.key(RallyConstants.EDITOR_ACTION_PDC_KEY),
            PersistentDataType.STRING, action));
    }

    /** Display label for a marker handout ("Checkpoint N" / start / finish). */
    public String markerLabel(MarkerKind kind, int index) {
        return kind == MarkerKind.CHECKPOINT
            ? messages.text("checkpoint_item_name", "{index}", String.valueOf(index + 1))
            : messages.text(kind == MarkerKind.START ? "marker_start_label" : "marker_finish_label");
    }

    /** Handout item for one marker line, built from the race's block material. */
    public Optional<ItemStack> buildMarkerItem(RaceDefinition race, MarkerKind kind, int index) {
        Material material = com.rally.infrastructure.parse.Materials.material(race.markerMaterial(kind)).orElse(null);
        if (material == null) {
            return Optional.empty();
        }
        ItemStack item = new ItemStack(material);
        item.editMeta(meta -> {
            meta.displayName(ColorCodes.component(markerLabel(kind, index)));
            meta.lore(java.util.List.of(ColorCodes.component(
                messages.text("marker_item_lore", "{race}", race.name()))));
            MarkerCodec.stampItem(meta, race.id(), kind, index);
            meta.getPersistentDataContainer().set(RallyConstants.key(RallyConstants.EDITOR_ACTION_PDC_KEY),
                PersistentDataType.STRING, "give_marker");
        });
        return Optional.of(item);
    }

    /** "Golden Block" style material name for display. */
    public String prettyMaterial(Material material) {
        String[] parts = material.name().toLowerCase(Locale.ROOT).split("_");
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
