package com.rally.plugin.runtime.prompt;

import com.rally.plugin.runtime.Messages;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * Captures the next chat message of a player and routes it to the active
 * prompt. Paper fires chat asynchronously: the handler re-dispatches onto
 * the main thread, which is where prompt logic touches plugin state.
 */
@Singleton
public final class ChatPromptManager implements Listener {

    public static final String CANCEL_KEYWORD = "cancel";

    public record Capture(String raceId, ChatPrompt prompt) {
    }

    private final Map<UUID, Capture> captures = new ConcurrentHashMap<>();
    private final Logger logger;
    private final Messages messages;
    private final JavaPlugin plugin;

    @Inject
    public ChatPromptManager(Logger logger, Messages messages, JavaPlugin plugin) {
        this.logger = logger;
        this.messages = messages;
        this.plugin = plugin;
    }

    /** Arms capture for the player's next chat message. */
    public void begin(Player player, String raceId, ChatPrompt prompt) {
        captures.put(player.getUniqueId(), new Capture(raceId, prompt));
        player.closeInventory();
        player.sendMessage(messages.format("prompt_start", "{keyword}", CANCEL_KEYWORD));
    }

    public boolean isCapturing(UUID playerId) {
        return captures.containsKey(playerId);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(io.papermc.paper.event.player.AsyncChatEvent event) {
        Capture capture = captures.remove(event.getPlayer().getUniqueId());
        if (capture == null) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        String input = PlainTextComponentSerializer.plainText().serialize(event.message()).trim();

        Bukkit.getScheduler().runTask(plugin, () -> {
            try {
                if (input.equalsIgnoreCase(CANCEL_KEYWORD)) {
                    player.sendMessage(messages.format("prompt_cancelled"));
                    return;
                }
                capture.prompt().handle(player, capture.raceId(), input);
            } catch (Exception e) {
                logger.warning("Prompt failed: " + e.getMessage());
                player.sendMessage(messages.format("prompt_error"));
            }
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        captures.remove(event.getPlayer().getUniqueId());
    }
}
