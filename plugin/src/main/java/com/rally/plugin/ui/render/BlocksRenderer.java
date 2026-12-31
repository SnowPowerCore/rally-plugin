package com.rally.plugin.ui.render;

import com.rally.core.RallyConstants;
import com.rally.core.model.MarkerKind;
import com.rally.core.model.RaceDefinition;
import com.rally.plugin.runtime.Messages.Localized;
import com.rally.plugin.ui.InventoryRenderer;
import com.rally.plugin.ui.RaceEditorHolder;
import com.rally.plugin.ui.UiComponents;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/** Multi-page list of every placeable block material for marker picking. */
@Singleton
public final class BlocksRenderer implements InventoryRenderer {

    public static final String INVENTORY_ID = "rally_blocks";

    private static final int PAGE_SIZE = 45;

    private final UiComponents ui;
    private final com.rally.plugin.runtime.Messages messages;

    @Inject
    public BlocksRenderer(UiComponents ui, com.rally.plugin.runtime.Messages messages) {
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
        MarkerKind kind = parseKind(holder.arg());
        if (kind == null) {
            return;
        }

        List<Material> placeable = new ArrayList<>();
        for (Material material : Material.values()) {
            if (material.isBlock()
                    && material.isItem()
                    && !material.isAir()
                    && !material.name().startsWith("LEGACY_")) {
                placeable.add(material);
            }
        }
        placeable.sort(Comparator.comparing(Material::name));

        var loc = messages.forPlayer(player);
        List<ItemStack> icons = new ArrayList<>();
        for (Material material : placeable) {
            icons.add(icon(loc, race, kind, material));
        }
        RacersRenderer.paginate(ui, loc, inventory, icons, holder);
    }

    private ItemStack icon(Localized loc, RaceDefinition race, MarkerKind kind, Material material) {
        ItemStack icon = new ItemStack(material);
        icon.editMeta(meta -> {
            String label =
                    race.markerMaterial(kind).equals(material.name())
                            ? loc.text(
                                    "blocks_entry_selected",
                                    "{material}",
                                    ui.prettyMaterial(material))
                            : loc.text("blocks_entry", "{material}", ui.prettyMaterial(material));
            ui.rename(icon, label);
            meta.getPersistentDataContainer()
                    .set(
                            RallyConstants.key(RallyConstants.EDITOR_ACTION_PDC_KEY),
                            PersistentDataType.STRING,
                            "pick_block");
            meta.getPersistentDataContainer()
                    .set(
                            RallyConstants.key(RallyConstants.BLOCK_KIND_PDC_KEY),
                            PersistentDataType.STRING,
                            kind.name());
            meta.getPersistentDataContainer()
                    .set(
                            RallyConstants.key(RallyConstants.BLOCK_MATERIAL_PDC_KEY),
                            PersistentDataType.STRING,
                            material.name());
        });
        return icon;
    }

    private MarkerKind parseKind(String arg) {
        try {
            return MarkerKind.valueOf(arg == null ? "START" : arg);
        } catch (IllegalArgumentException e) {
            return MarkerKind.START;
        }
    }
}
