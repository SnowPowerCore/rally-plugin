package com.rally.plugin.runtime.prompt;

import com.rally.plugin.runtime.Messages;
import com.rally.plugin.runtime.Settings;
import com.rally.plugin.ui.RaceUiService;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

/**
 * Captures the next chat message of a player and routes it to the active prompt — the omega-racing
 * pattern: every capture is token-guarded and self-cancelling. A repeating runnable renders an
 * action-bar countdown and auto-cancels the prompt when it expires (closing cleanly instead of
 * listening forever); Paper fires chat asynchronously, so the handler re-dispatches onto the main
 * thread with a token check that drops late events for prompts that already ended.
 */
@Singleton
public final class ChatPromptManager implements Listener {

    public static final String CANCEL_KEYWORD = "cancel";

    private record Capture(
            String raceId,
            ChatPrompt prompt,
            long expiresAtMillis,
            long token,
            BukkitTask actionBarTask,
            Messages.Localized loc) {}

    private final Map<UUID, Capture> captures = new ConcurrentHashMap<>();
    private final AtomicLong tokens = new AtomicLong();
    private final Logger logger;
    private final Messages messages;
    private final Settings settings;
    private final RaceUiService ui;
    private final JavaPlugin plugin;

    @Inject
    public ChatPromptManager(
            Logger logger,
            Messages messages,
            Settings settings,
            RaceUiService ui,
            JavaPlugin plugin) {
        this.logger = logger;
        this.messages = messages;
        this.settings = settings;
        this.ui = ui;
        this.plugin = plugin;
    }

    /** Arms capture for the player's next chat message, with a countdown. */
    public void begin(Player player, String raceId, ChatPrompt prompt) {
        UUID playerId = player.getUniqueId();
        end(playerId); // a new prompt replaces a pending one

        Messages.Localized loc = messages.forPlayer(player);
        long token = tokens.incrementAndGet();
        long expiresAtMillis = System.currentTimeMillis() + settings.promptTimeoutTicks() * 50L;
        AtomicReference<BukkitTask> actionBarRef = new AtomicReference<>();

        BukkitTask actionBar =
                Bukkit.getScheduler()
                        .runTaskTimer(
                                plugin,
                                () -> {
                                    Capture current = captures.get(playerId);
                                    if (current == null || current.token() != token) {
                                        cancelQuietly(
                                                actionBarRef.get()); // stale task — self-cancel
                                        return;
                                    }
                                    long millisLeft =
                                            current.expiresAtMillis() - System.currentTimeMillis();
                                    if (millisLeft <= 0L) {
                                        cancelQuietly(actionBarRef.get());
                                        expire(playerId, current);
                                        return;
                                    }
                                    long secondsLeft = (millisLeft + 999L) / 1000L;
                                    player.sendActionBar(
                                            current.loc()
                                                    .format(
                                                            "prompt_countdown",
                                                            "{seconds}",
                                                            String.valueOf(secondsLeft),
                                                            "{keyword}",
                                                            CANCEL_KEYWORD));
                                },
                                0L,
                                20L);
        actionBarRef.set(actionBar);

        captures.put(playerId, new Capture(raceId, prompt, expiresAtMillis, token, actionBar, loc));
        player.closeInventory();
        player.sendMessage(loc.format("prompt_start", "{keyword}", CANCEL_KEYWORD));
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(io.papermc.paper.event.player.AsyncChatEvent event) {
        Capture capture = captures.get(event.getPlayer().getUniqueId());
        if (capture == null) {
            return;
        }
        if (System.currentTimeMillis() > capture.expiresAtMillis()) {
            return; // already expired — let the message pass as normal chat
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        String input = PlainTextComponentSerializer.plainText().serialize(event.message()).trim();

        Bukkit.getScheduler().runTask(plugin, () -> handleInput(player, capture, input));
    }

    /** Main-thread input dispatch; stale events (ended prompt) are dropped. */
    private void handleInput(Player player, Capture capture, String input) {
        UUID playerId = player.getUniqueId();
        Capture current = captures.get(playerId);
        if (current == null || current.token() != capture.token()) {
            return;
        }

        if (input.isEmpty()) {
            player.sendMessage(capture.loc().format("prompt_empty", "{keyword}", CANCEL_KEYWORD));
            return; // prompt stays armed; the countdown keeps ticking
        }

        if (input.equalsIgnoreCase(CANCEL_KEYWORD)) {
            finish(playerId, current);
            player.sendMessage(capture.loc().format("prompt_cancelled"));
            reopen(player, current, null);
            return;
        }

        String nextInventoryId;
        try {
            nextInventoryId = current.prompt().handle(player, current.raceId(), input);
        } catch (Exception e) {
            logger.warning("Prompt failed: " + e.getMessage());
            player.sendMessage(capture.loc().format("prompt_error"));
            return; // prompt stays armed; the player can retry or cancel
        }
        finish(playerId, current);
        reopen(player, current, nextInventoryId);
    }

    /** Timeout auto-cancel: notifies the player and reopens the editor. */
    private void expire(UUID playerId, Capture current) {
        if (!captures.remove(playerId, current)) {
            return;
        }
        cancelQuietly(current.actionBarTask());
        Player player = Bukkit.getPlayer(playerId);
        if (player == null) {
            return;
        }
        player.sendMessage(current.loc().format("prompt_timeout"));
        player.sendActionBar(Component.empty());
        reopen(player, current, null);
    }

    private void finish(UUID playerId, Capture current) {
        captures.remove(playerId, current);
        cancelQuietly(current.actionBarTask());
        Player player = Bukkit.getPlayer(playerId);
        if (player != null) {
            player.sendActionBar(Component.empty());
        }
    }

    /** Ends a pending prompt without notifications (new prompt / quit). */
    private void end(UUID playerId) {
        Capture current = captures.remove(playerId);
        if (current != null) {
            cancelQuietly(current.actionBarTask());
        }
    }

    private void reopen(Player player, Capture current, String nextInventoryId) {
        String inventoryId =
                nextInventoryId != null && !nextInventoryId.isBlank()
                        ? nextInventoryId
                        : current.prompt().reopenInventoryId();
        if (inventoryId != null) {
            ui.open(player, inventoryId, current.raceId(), 0);
        }
    }

    private static void cancelQuietly(BukkitTask task) {
        if (task != null) {
            task.cancel();
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        end(event.getPlayer().getUniqueId());
    }
}
