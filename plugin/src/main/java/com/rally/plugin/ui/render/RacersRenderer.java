package com.rally.plugin.ui.render;

import com.rally.core.RallyConstants;
import com.rally.core.model.RaceDefinition;
import com.rally.plugin.runtime.Messages.Localized;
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

/** Paginated online-player picker: click toggles racer membership. */
@Singleton
public final class RacersRenderer implements InventoryRenderer {

    public static final String INVENTORY_ID = "rally_racers";

    private static final int PAGE_SIZE = 45;

    private final UiComponents ui;
    private final com.rally.plugin.runtime.Messages messages;

    @Inject
    public RacersRenderer(UiComponents ui, com.rally.plugin.runtime.Messages messages) {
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
        var heads = new java.util.ArrayList<ItemStack>();
        for (Player online : Bukkit.getOnlinePlayers()) {
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            head.editMeta(meta -> {
                if (meta instanceof org.bukkit.inventory.meta.SkullMeta skull) {
                    skull.setOwningPlayer(online);
                }
                boolean added = race.isRacer(online.getUniqueId());
                ui.rename(
                        head,
                        messages.forPlayer(player)
                                .text(
                                        added ? "racers_entry_remove" : "racers_entry_add",
                                        "{player}",
                                        online.getName()));
                meta.getPersistentDataContainer()
                        .set(
                                RallyConstants.key(RallyConstants.EDITOR_ACTION_PDC_KEY),
                                PersistentDataType.STRING,
                                "toggle_racer");
                meta.getPersistentDataContainer()
                        .set(
                                RallyConstants.key(RallyConstants.RACER_UUID_PDC_KEY),
                                PersistentDataType.STRING,
                                online.getUniqueId().toString());
            });
            heads.add(head);
        }
        paginate(ui, messages.forPlayer(player), inventory, heads, holder);
    }

    /** Shared pagination: content into slots 0..44, page labels on the arrows. */
    static void paginate(
            UiComponents ui,
            Localized loc,
            Inventory inventory,
            java.util.List<ItemStack> cards,
            RaceEditorHolder holder) {
        int pageSize = PAGE_SIZE;
        int maxPage = Math.max(0, (cards.size() - 1) / pageSize);
        int page = Math.min(Math.max(0, holder.page()), maxPage);
        for (int i = 0; i < pageSize; i++) {
            int index = page * pageSize + i;
            inventory.setItem(i, index < cards.size() ? cards.get(index) : null);
        }
        String label =
                loc.text(
                        "page_label",
                        "{page}",
                        String.valueOf(page + 1),
                        "{pages}",
                        String.valueOf(maxPage + 1));
        ItemStack prev = ui.firstByReference(inventory, "rally:ui/page_prev");
        if (prev != null) {
            ui.rename(prev, label);
        }
        ItemStack next = ui.firstByReference(inventory, "rally:ui/page_next");
        if (next != null) {
            ui.rename(next, label);
        }
    }
}
