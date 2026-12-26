package com.rally.plugin.runtime.run;

import com.rally.core.TimeFormat;
import com.rally.core.model.RaceDefinition;
import com.rally.core.model.RaceRun;
import com.rally.core.model.RunResult;
import com.rally.plugin.runtime.Messages;
import com.rally.plugin.runtime.RaceManager;
import com.rally.plugin.runtime.display.RaceScoreboardService;
import com.rally.plugin.runtime.place.MarkerCodec;
import com.rally.infrastructure.storage.ActiveRunsRepository;
import com.rally.infrastructure.storage.ResultsRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Owns run state: start on the start line, ordered checkpoints, finish.
 * All mutations happen on the main thread (move events); persistence
 * snapshots are handed to async tasks by the caller.
 */
@Singleton
public final class RaceRunService {

    private final RaceManager races;
    private final ActiveRunsRepository activeRuns;
    private final ResultsRepository results;
    private final Messages messages;
    private final org.bukkit.plugin.java.JavaPlugin plugin;
    private final RaceScoreboardService scoreboards;
    private final Map<String, Map<UUID, RaceRun>> runsByRace = new LinkedHashMap<>();
    /** Last pass of each checkpoint index per race, for delta comparisons. */
    private final Map<String, Map<Integer, LastPass>> lastCheckpointPass = new LinkedHashMap<>();
    private final List<Consumer<RaceRun>> finishHandlers = new ArrayList<>();

    private record LastPass(UUID racerId, long offsetMillis) {
    }

    @Inject
    public RaceRunService(RaceManager races,
                          ActiveRunsRepository activeRuns,
                          ResultsRepository results,
                          Messages messages,
                          org.bukkit.plugin.java.JavaPlugin plugin,
                          RaceScoreboardService scoreboards) {
        this.races = races;
        this.activeRuns = activeRuns;
        this.results = results;
        this.messages = messages;
        this.plugin = plugin;
        this.scoreboards = scoreboards;
    }

    public void addFinishHandler(Consumer<RaceRun> handler) {
        finishHandlers.add(handler);
    }

    public void loadPersisted() {
        for (Map.Entry<String, RaceDefinition> entry : races.all().entrySet()) {
            List<RaceRun> persisted = activeRuns.load(entry.getKey());
            if (!persisted.isEmpty()) {
                Map<UUID, RaceRun> byRacer = new LinkedHashMap<>();
                for (RaceRun run : persisted) {
                    if (!run.isFinished()) {
                        byRacer.put(run.racerId(), run);
                    }
                }
                if (!byRacer.isEmpty()) {
                    runsByRace.put(entry.getKey(), byRacer);
                }
            }
        }
    }

    public RaceRun activeRun(String raceId, UUID racerId) {
        Map<UUID, RaceRun> byRacer = runsByRace.get(raceId);
        return byRacer == null ? null : byRacer.get(racerId);
    }

    public List<RaceRun> activeRuns(String raceId) {
        Map<UUID, RaceRun> byRacer = runsByRace.get(raceId);
        return byRacer == null ? List.of() : List.copyOf(byRacer.values());
    }

    public void onCrossing(UUID racerId, String racerName, MarkerCodec.MarkerDescriptor marker, long epochMillis) {
        RaceDefinition race = races.get(marker.raceId()).orElse(null);
        if (race == null || !race.hasStartAndFinish()) {
            return;
        }

        RaceRun run = activeRun(marker.raceId(), racerId);
        switch (marker.kind()) {
            case START -> handleStart(race, racerId, racerName, marker, run, epochMillis);
            case CHECKPOINT -> handleCheckpoint(race, racerId, racerName, marker, run, epochMillis);
            case FINISH -> handleFinish(race, racerName, marker, run, epochMillis);
        }
    }

    private void handleStart(RaceDefinition race, UUID racerId, String racerName,
                             MarkerCodec.MarkerDescriptor marker, RaceRun run, long now) {
        if (run != null && !run.isFinished()) {
            return; // already running — re-crossing the start line is ignored
        }
        RaceRun started = new RaceRun(racerId, racerName, now);
        runsByRace.computeIfAbsent(race.id(), k -> new LinkedHashMap<>()).put(racerId, started);
        broadcast(race, "run_started", "{player}", racerName);
    }

    private void handleCheckpoint(RaceDefinition race, UUID racerId, String racerName,
                                  MarkerCodec.MarkerDescriptor marker, RaceRun run, long now) {
        if (run == null || run.isFinished()) {
            return;
        }
        int expected = run.checkpointsPassed();
        if (marker.index() != expected) {
            return; // wrong order — silently ignored on the hot path
        }
        run.passCheckpoint(now);
        int total = race.checkpointCount();
        if (total > 0) {
            broadcast(race, "checkpoint_passed",
                "{player}", racerName,
                "{count}", String.valueOf(run.checkpointsPassed()),
                "{total}", String.valueOf(total),
                "{time}", TimeFormat.format(run.elapsedAt(now)));
        }
        // Record the pass so later racers can compare their delta against it.
        lastCheckpointPass.computeIfAbsent(race.id(), k -> new LinkedHashMap<>())
            .put(marker.index(), new LastPass(racerId, run.elapsedAt(now)));
    }

    private void handleFinish(RaceDefinition race, String racerName,
                              MarkerCodec.MarkerDescriptor marker, RaceRun run, long now) {
        if (run == null || run.isFinished()) {
            return;
        }
        if (run.checkpointsPassed() < race.checkpointCount()) {
            broadcast(race, "finish_missing_checkpoints", "{player}", racerName);
            return;
        }
        run.finish(now);
        long time = run.finishTimeMillis();
        results.save(race.id(), appendResult(race.id(),
            new RunResult(run.racerId(), racerName, run.startEpochMillis(), now, time,
                run.checkpointsPassed(), List.copyOf(run.checkpointEpochMillis()))));
        runsByRace.get(race.id()).remove(run.racerId());
        broadcast(race, "run_finished",
            "{player}", racerName,
            "{time}", TimeFormat.format(time));
        for (Consumer<RaceRun> handler : finishHandlers) {
            handler.accept(run);
        }
        flushRaceAsync(race.id());
        Player racer = Bukkit.getPlayer(run.racerId());
        if (racer != null) {
            Bukkit.getScheduler().runTask(plugin, () -> scoreboards.clear(racer));
        }
    }

    private List<RunResult> appendResult(String raceId, RunResult result) {
        List<RunResult> existing = new ArrayList<>(results.load(raceId));
        existing.add(result);
        return existing;
    }

    public void cancelRun(String raceId, UUID racerId) {
        Map<UUID, RaceRun> byRacer = runsByRace.get(raceId);
        if (byRacer != null) {
            byRacer.remove(racerId);
        }
    }

    /** Snapshot of one race's runs, safe to serialize from an async task. */
    public List<RaceRun> snapshot(String raceId) {
        return activeRuns(raceId);
    }

    public void flushRaceAsync(String raceId) {
        List<RaceRun> snapshot = snapshot(raceId);
        org.bukkit.Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
                if (snapshot.isEmpty()) {
                    activeRuns.clear(raceId);
                } else {
                    activeRuns.save(raceId, snapshot);
                }
            });
    }

    public void saveAllSync() {
        for (Map.Entry<String, Map<UUID, RaceRun>> entry : runsByRace.entrySet()) {
            List<RaceRun> runs = List.copyOf(entry.getValue().values());
            if (runs.isEmpty()) {
                activeRuns.clear(entry.getKey());
            } else {
                activeRuns.save(entry.getKey(), runs);
            }
        }
    }

    public void clearRace(String raceId) {
        runsByRace.remove(raceId);
        lastCheckpointPass.remove(raceId);
    }

    /**
     * Offset of the last (other) racer passing the given checkpoint index,
     * for delta comparison; empty when no one has passed it before.
     */
    public java.util.OptionalLong previousCheckpointOffset(String raceId, int checkpointIndex, UUID racerId) {
        Map<Integer, LastPass> byIndex = lastCheckpointPass.get(raceId);
        if (byIndex == null) {
            return java.util.OptionalLong.empty();
        }
        LastPass pass = byIndex.get(checkpointIndex);
        if (pass == null || pass.racerId().equals(racerId)) {
            return java.util.OptionalLong.empty();
        }
        return java.util.OptionalLong.of(pass.offsetMillis());
    }

    private void broadcast(RaceDefinition race, String key, String... placeholders) {
        String[] args = new String[placeholders.length + 2];
        args[0] = "{race}";
        args[1] = race.name();
        System.arraycopy(placeholders, 0, args, 2, placeholders.length);
        Bukkit.broadcast(messages.format(key, args));
    }
}
