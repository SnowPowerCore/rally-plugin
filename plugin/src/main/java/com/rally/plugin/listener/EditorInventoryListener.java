package com.rally.plugin.listener;

import com.rally.core.RallyConstants;
import com.rally.core.model.RaceDefinition;
import com.rally.plugin.runtime.Messages;
import com.rally.plugin.runtime.RaceAccess;
import com.rally.plugin.runtime.RaceManager;
import com.rally.plugin.ui.RaceEditorHolder;
import com.rally.plugin.ui.action.EditorAction;
import com.rally.plugin.ui.action.EditorActionContext;
import com.rally.plugin.ui.action.EditorActionFactory;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.Optional;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/**
 * Generic editor click routing (omega-interactable pattern): the item's PDC action name is resolved
 * to an {@link EditorAction} class and executed. This listener contains no behavior itself — adding
 * an action means adding an action class; the name mapping is data in items.json. Race ownership is
 * enforced here once for every setup screen.
 */
@Singleton
public final class EditorInventoryListener implements Listener {

    private final EditorActionFactory actions;
    private final RaceManager races;
    private final Messages messages;

    @Inject
    public EditorInventoryListener(
            EditorActionFactory actions, RaceManager races, Messages messages) {
        this.actions = actions;
        this.races = races;
        this.messages = messages;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof RaceEditorHolder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() != event.getInventory()) {
            return; // ignore own-inventory clicks
        }
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType() == Material.AIR || !clicked.hasItemMeta()) {
            return;
        }

        RaceDefinition race = races.get(holder.raceId()).orElse(null);
        if (race != null && !RaceAccess.canManage(race, player)) {
            RaceAccess.deny(player, messages, race);
            return;
        }

        String actionName =
                Optional.ofNullable(clicked.getItemMeta())
                        .map(meta ->
                                meta.getPersistentDataContainer()
                                        .get(
                                                RallyConstants.key(
                                                        RallyConstants.EDITOR_ACTION_PDC_KEY),
                                                PersistentDataType.STRING))
                        .orElse("noop");

        actions.create(actionName)
                .ifPresent(
                        action -> action.execute(new EditorActionContext(player, holder, clicked)));
    }
}
