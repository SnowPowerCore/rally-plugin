package com.rally.plugin.bootstrap;

import com.rally.core.RallyConstants;
import com.rally.core.model.RaceDefinition;
import com.rally.core.model.RaceStage;
import com.rally.core.model.RacerEntry;
import com.rally.infrastructure.inv.InventoryLoader;
import com.rally.infrastructure.item.ItemRegistry;
import com.rally.plugin.command.RallyCommand;
import com.rally.plugin.listener.EditorInventoryListener;
import com.rally.plugin.listener.MarkerBlockListener;
import com.rally.plugin.listener.RaceCrossingListener;
import com.rally.plugin.runtime.Messages;
import com.rally.plugin.runtime.RaceManager;
import com.rally.plugin.runtime.Settings;
import com.rally.plugin.runtime.beacon.CheckpointBeaconService;
import com.rally.plugin.runtime.display.RaceScoreboardService;
import com.rally.plugin.runtime.display.RaceTimingService;
import com.rally.plugin.runtime.display.StartCountdownService;
import com.rally.plugin.runtime.pause.RacePauseListener;
import com.rally.plugin.runtime.pause.RacePauseService;
import com.rally.plugin.runtime.place.CrossingIndex;
import com.rally.plugin.runtime.prompt.ChatPromptManager;
import com.rally.plugin.runtime.run.RaceRunService;
import jakarta.inject.Inject;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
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
    private final RacePauseListener pauseListener;
    private final ItemRegistry items;
    private final InventoryLoader inventories;
    private final Settings settings;
    private final Messages messages;
    private final CheckpointBeaconService beacons;
    private final RaceScoreboardService scoreboards;
    private final StartCountdownService countdown;
    private final RacePauseService pauses;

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
                          RacePauseListener pauseListener,
                          ItemRegistry items,
                          InventoryLoader inventories,
                          Settings settings,
                          Messages messages,
                          CheckpointBeaconService beacons,
                          RaceScoreboardService scoreboards,
                          StartCountdownService countdown,
                          RacePauseService pauses) {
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
        this.pauseListener = pauseListener;
        this.items = items;
        this.inventories = inventories;
        this.settings = settings;
        this.messages = messages;
        this.beacons = beacons;
        this.scoreboards = scoreboards;
        this.countdown = countdown;
        this.pauses = pauses;
    }

    public void onEnable() {
        seedDefaultConfigs();

        races.load();

        // Stage compensation after restart: anything stuck in RUNNING (or
        // PAUSED — the freeze and pause clock are memory-only) goes back to
        // READY; persisted active runs are kept so timing resumes.
        for (RaceDefinition race : races.all().values()) {
            if (race.stage() == RaceStage.RUNNING || race.stage() == RaceStage.PAUSED) {
                RaceStage previous = race.stage();
                race.setStage(RaceStage.READY);
                races.save(race);
                plugin.getLogger().info("Stage compensation: " + race.id() + " " + previous + " -> READY");
            }
        }
        // A soft reload keeps players online with stale rally sidebars; after
        // the revert above no race is RUNNING, so drop every board (the timing
        // loop re-renders racers of any still-RUNNING race within one period).
        scoreboards.clearAllOnline();

        runs.loadPersisted();

        Runnable rebuildCrossingIndex = () -> crossingIndex.rebuild(races.all());
        races.addChangeListener(rebuildCrossingIndex);
        rebuildCrossingIndex.run();

        // Beacon lighting follows race definitions: recomputes beam columns
        // lazily and drops lights of deleted races.
        races.addChangeListener(() -> beacons.racesChanged(races.all()));
        // Runs, checkpoint deltas and jump penalties die with their race.
        races.addChangeListener(() -> runs.racesChanged(races.all()));

        // Deletion compensation: the change listeners above already dropped
        // their per-race state; this clears what they cannot reach — the
        // captured countdown task, the removed racers' sidebars, and the
        // persisted active runs (an empty flush deletes the stored file, so a
        // recreated race id cannot resurrect old runs).
        races.addDeleteListener(race -> {
            countdown.cancelCountdown(race.id());
            pauses.cancelPause(race.id()); // unfreezes racers of a deleted paused race
            for (RacerEntry racer : race.racers()) {
                Player player = Bukkit.getPlayer(racer.playerId());
                if (player != null) {
                    scoreboards.clear(player);
                }
            }
            runs.flushRaceAsync(race.id());
        });

        PluginCommand command = plugin.getCommand("rally");
        if (command != null) {
            command.setExecutor(rallyCommand);
            command.setTabCompleter(rallyCommand);
        }

        Bukkit.getPluginManager().registerEvents(crossingListener, plugin);
        Bukkit.getPluginManager().registerEvents(markerBlockListener, plugin);
        Bukkit.getPluginManager().registerEvents(editorInventoryListener, plugin);
        Bukkit.getPluginManager().registerEvents(chatPromptManager, plugin);
        Bukkit.getPluginManager().registerEvents(pauseListener, plugin);

        timing.start();
        beacons.start();
        plugin.getLogger().info("Rally enabled — " + races.all().size() + " race(s) loaded");
    }

    public void onDisable() {
        beacons.stop();
        beacons.clearAll();
        timing.stop();
        runs.saveAllSync();
        scoreboards.clearAllOnline();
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
