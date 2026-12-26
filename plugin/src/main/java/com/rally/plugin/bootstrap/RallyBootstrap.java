package com.rally.plugin.bootstrap;

import com.rally.core.RallyConstants;
import com.rally.core.model.RaceDefinition;
import com.rally.core.model.RaceStage;
import com.rally.infrastructure.inv.InventoryLoader;
import com.rally.infrastructure.item.ItemRegistry;
import com.rally.plugin.command.RallyCommand;
import com.rally.plugin.listener.EditorInventoryListener;
import com.rally.plugin.listener.MarkerBlockListener;
import com.rally.plugin.listener.RaceCrossingListener;
import com.rally.plugin.runtime.Messages;
import com.rally.plugin.runtime.RaceManager;
import com.rally.plugin.runtime.Settings;
import com.rally.plugin.runtime.display.RaceTimingService;
import com.rally.plugin.runtime.display.StartCountdownService;
import com.rally.plugin.runtime.place.CrossingIndex;
import com.rally.plugin.runtime.prompt.ChatPromptManager;
import com.rally.plugin.runtime.run.RaceRunService;
import jakarta.inject.Inject;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Level;

/**
 * Owns all registration: default config seeding, command wiring, listener
 * registration, task lifecycle, stage compensation on restart, and load/save
 * of persistent state.
 */
public final class RallyBootstrap {

    private final JavaPlugin plugin;
    private final RallyCommand rallyCommand;
    private final RaceManager races;
    private final RaceRunService runs;
    private final RaceTimingService timing;
    private final CrossingIndex crossingIndex;
    private final RaceCrossingListener crossingListener;
    private final MarkerBlockListener markerBlockListener;
    private final EditorInventoryListener editorInventoryListener;
    private final ChatPromptManager chatPromptManager;
    private final StartCountdownService startCountdown;
    private final ItemRegistry items;
    private final InventoryLoader inventories;
    private final Settings settings;
    private final Messages messages;

    @Inject
    public RallyBootstrap(JavaPlugin plugin,
                          RallyCommand rallyCommand,
                          RaceManager races,
                          RaceRunService runs,
                          RaceTimingService timing,
                          CrossingIndex crossingIndex,
                          RaceCrossingListener crossingListener,
                          MarkerBlockListener markerBlockListener,
                          EditorInventoryListener editorInventoryListener,
                          ChatPromptManager chatPromptManager,
                          StartCountdownService startCountdown,
                          ItemRegistry items,
                          InventoryLoader inventories,
                          Settings settings,
                          Messages messages) {
        this.plugin = plugin;
        this.rallyCommand = rallyCommand;
        this.races = races;
        this.runs = runs;
        this.timing = timing;
        this.crossingIndex = crossingIndex;
        this.crossingListener = crossingListener;
        this.markerBlockListener = markerBlockListener;
        this.editorInventoryListener = editorInventoryListener;
        this.chatPromptManager = chatPromptManager;
        this.startCountdown = startCountdown;
        this.items = items;
        this.inventories = inventories;
        this.settings = settings;
        this.messages = messages;
    }

    public void onEnable() {
        seedDefaultConfigs();

        races.load();

        // Stage compensation after restart: anything stuck in RUNNING goes
        // back to READY; persisted active runs are kept so timing resumes.
        for (RaceDefinition race : races.all().values()) {
            if (race.stage() == RaceStage.RUNNING) {
                race.setStage(RaceStage.READY);
                races.save(race);
                plugin.getLogger().info("Stage compensation: " + race.id() + " RUNNING -> READY");
            }
        }

        runs.loadPersisted();

        Runnable rebuildCrossingIndex = () -> crossingIndex.rebuild(races.all());
        races.addChangeListener(rebuildCrossingIndex);
        rebuildCrossingIndex.run();

        PluginCommand command = plugin.getCommand("rally");
        if (command != null) {
            command.setExecutor(rallyCommand);
            command.setTabCompleter(rallyCommand);
        }

        Bukkit.getPluginManager().registerEvents(crossingListener, plugin);
        Bukkit.getPluginManager().registerEvents(markerBlockListener, plugin);
        Bukkit.getPluginManager().registerEvents(editorInventoryListener, plugin);
        Bukkit.getPluginManager().registerEvents(chatPromptManager, plugin);
        Bukkit.getPluginManager().registerEvents(startCountdown, plugin);

        timing.start();
        plugin.getLogger().info("Rally enabled — " + races.all().size() + " race(s) loaded");
    }

    public void onDisable() {
        timing.stop();
        runs.saveAllSync();
    }

    private void seedDefaultConfigs() {
        copyIfMissing(RallyConstants.SETTINGS_FILE_NAME);
        copyIfMissing(RallyConstants.MESSAGES_FILE_NAME);
        copyIfMissing(RallyConstants.ITEMS_FILE_NAME);
        copyIfMissing(RallyConstants.INVS_FILE_NAME);
        settings.reload();
        messages.reload();
        items.reload();
        inventories.reload();
    }

    private void copyIfMissing(String fileName) {
        Path target = plugin.getDataFolder().toPath().resolve(fileName);
        if (Files.exists(target)) {
            return;
        }
        try (InputStream in = plugin.getResource("defaults/" + fileName)) {
            if (in == null) {
                plugin.getLogger().warning("Missing default resource: defaults/" + fileName);
                return;
            }
            Files.createDirectories(target.getParent());
            Files.copy(in, target);
            plugin.getLogger().info("Seeded default " + fileName);
        } catch (IOException e) {
            plugin.getLogger().log(Level.WARNING, "Cannot seed " + fileName + ": " + e.getMessage(), e);
        }
    }
}
