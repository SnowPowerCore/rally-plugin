package com.rally.plugin.ui;

import com.google.gson.JsonObject;
import com.rally.core.RallyConstants;
import com.rally.core.model.MarkerKind;
import com.rally.core.model.RaceDefinition;
import com.rally.infrastructure.inv.InvSlot;
import com.rally.infrastructure.inv.InventoryDefinition;
import com.rally.infrastructure.inv.InventoryLoader;
import com.rally.infrastructure.item.ItemDefinition;
import com.rally.infrastructure.item.ItemRegistry;
import com.rally.infrastructure.parse.ColorCodes;
import com.rally.infrastructure.parse.Locales;
import com.rally.plugin.runtime.place.MarkerCodec;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/**
 * Opens editor inventories from their JSON layouts and dispatches dynamic content to the {@link
 * InventoryRenderer} registered for that layout id. Layout, title and layout-item decoration live
 * here; everything screen specific lives in its renderer class. Layout ids are owned by their
 * renderer classes and referenced from JSON — no central constants.
 */
@Singleton
public final class RaceUiService {

    private final InventoryLoader inventories;
    private final ItemRegistry items;
    private final com.rally.plugin.runtime.RaceManager races;
    private final com.rally.plugin.runtime.Messages messages;
    private final Map<String, InventoryRenderer> renderers;

    @Inject
    public RaceUiService(
            InventoryLoader inventories,
            ItemRegistry items,
            com.rally.plugin.runtime.RaceManager races,
            com.rally.plugin.runtime.Messages messages,
            Set<InventoryRenderer> rendererSet) {
        this.inventories = inventories;
        this.items = items;
        this.races = races;
        this.messages = messages;
        this.renderers =
                rendererSet.stream()
                        .collect(
                                Collectors.toMap(
                                        InventoryRenderer::inventoryId, Function.identity()));
    }

    public void open(Player player, String layoutId, String raceId, int page) {
        open(player, layoutId, raceId, page, null);
    }

    public void open(Player player, String layoutId, String raceId, int page, String arg) {
        InventoryDefinition layout = inventories.get(layoutId).orElse(null);
        RaceDefinition race = races.get(raceId).orElse(null);
        if (layout == null || race == null) {
            return;
        }

        RaceEditorHolder holder = new RaceEditorHolder(layoutId, race.id(), page, arg);
        String locale = messages.localeOf(player);
        // Localized title with dynamic placeholders; stage/kind names localized too.
        String titleRaw = Locales.pick(layout.titleLocales(), locale, layout.name());
        String kindArg = arg == null ? "" : arg;
        if (arg != null) {
            try {
                kindArg = messages.kind(locale, MarkerKind.valueOf(arg));
            } catch (IllegalArgumentException ignored) {
                // not a marker kind — keep the raw argument
            }
        }
        String title =
                titleRaw.replace("{race}", race.name())
                        .replace("{stage}", messages.stage(locale, race.stage()))
                        .replace("{kind}", kindArg);
        Inventory inventory =
                Bukkit.createInventory(holder, layout.size(), ColorCodes.component(title));
        holder.setInventory(inventory);

        for (InvSlot slot : layout.items()) {
            items.create(slot.referenceId(), locale)
                    .ifPresent(stack -> inventory.setItem(slot.slot(), decorated(stack, race)));
        }

        InventoryRenderer renderer = renderers.get(layoutId);
        if (renderer != null) {
            renderer.render(player, inventory, race, holder);
        }
        player.openInventory(inventory);
    }

    /** Stamps the editor action (and marker/block metadata) from additionalInfo into PDC. */
    private ItemStack decorated(ItemStack stack, RaceDefinition race) {
        Optional<ItemDefinition> definition = Optional.empty();
        String referenceId = null;
        if (stack.hasItemMeta()) {
            referenceId =
                    stack.getItemMeta()
                            .getPersistentDataContainer()
                            .get(
                                    RallyConstants.key(RallyConstants.ITEM_REFERENCE_PDC_KEY),
                                    org.bukkit.persistence.PersistentDataType.STRING);
        }
        if (referenceId != null) {
            definition = items.definition(referenceId);
        }
        if (definition.isEmpty() || definition.get().additionalInfo() == null) {
            return stack;
        }
        JsonObject additional = definition.get().additionalInfo();
        stack.editMeta(meta -> {
            meta.getPersistentDataContainer()
                    .set(
                            RallyConstants.key(RallyConstants.EDITOR_ACTION_PDC_KEY),
                            org.bukkit.persistence.PersistentDataType.STRING,
                            additional.has("editorAction")
                                    ? additional.get("editorAction").getAsString()
                                    : "noop");
            if (additional.has("layoutId")) {
                meta.getPersistentDataContainer()
                        .set(
                                RallyConstants.key(RallyConstants.EDITOR_LAYOUT_PDC_KEY),
                                org.bukkit.persistence.PersistentDataType.STRING,
                                additional.get("layoutId").getAsString());
            }
            if (additional.has("blockKind")) {
                meta.getPersistentDataContainer()
                        .set(
                                RallyConstants.key(RallyConstants.BLOCK_KIND_PDC_KEY),
                                org.bukkit.persistence.PersistentDataType.STRING,
                                additional.get("blockKind").getAsString());
            }
            if (additional.has("beaconColor")) {
                meta.getPersistentDataContainer()
                        .set(
                                RallyConstants.key(RallyConstants.BEACON_COLOR_PDC_KEY),
                                org.bukkit.persistence.PersistentDataType.STRING,
                                additional.get("beaconColor").getAsString());
            }
            if (additional.has("vehicleType")) {
                meta.getPersistentDataContainer()
                        .set(
                                RallyConstants.key(RallyConstants.VEHICLE_TYPE_PDC_KEY),
                                org.bukkit.persistence.PersistentDataType.STRING,
                                additional.get("vehicleType").getAsString());
            }
            if (additional.has("markerKind")) {
                MarkerCodec.stampItem(
                        meta,
                        race.id(),
                        com.rally.core.model.MarkerKind.valueOf(
                                additional.get("markerKind").getAsString()),
                        additional.has("markerIndex")
                                ? additional.get("markerIndex").getAsInt()
                                : 0);
            }
        });
        return stack;
    }
}
