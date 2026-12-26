package com.rally.plugin.ui.action;

import com.rally.plugin.ui.RaceEditorHolder;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * Context handed to every editor action: where the click happened and what
 * was clicked. Actions pull their services via constructor injection.
 */
public record EditorActionContext(Player player, RaceEditorHolder holder, ItemStack clicked) {

    public String raceId() {
        return holder.raceId();
    }
}
