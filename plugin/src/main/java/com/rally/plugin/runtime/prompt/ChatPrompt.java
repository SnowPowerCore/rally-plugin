package com.rally.plugin.runtime.prompt;

import org.bukkit.entity.Player;

/**
 * Chat prompt business logic. The manager owns capture lifecycle (timeout/cancel); each prompt owns
 * its input handling.
 */
public interface ChatPrompt {

    /**
     * @return inventory id to reopen after input, or null to just close.
     */
    String handle(Player player, String raceId, String input);

    /**
     * @return inventory id to reopen on cancel or timeout, or null to stay closed.
     */
    default String reopenInventoryId() {
        return null;
    }
}
