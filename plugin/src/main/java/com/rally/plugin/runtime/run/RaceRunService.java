package com.rally.plugin.runtime.run;

import com.rally.core.TimeFormat;
import com.rally.core.model.RaceDefinition;
import com.rally.core.model.RaceRun;
import com.rally.core.model.RacerEntry;
import com.rally.core.model.RunResult;
import com.rally.plugin.runtime.Messages;
import com.rally.plugin.runtime.RaceManager;
import com.rally.plugin.runtime.beacon.CheckpointBeaconService;
import com.rally.plugin.runtime.display.StartCountdownService;
import com.rally.plugin.runtime.place.MarkerCodec;
import com.rally.infrastructure.storage.ActiveRunsRepository;
import com.rally.infrastructure.storage.ResultsRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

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
    private final CheckpointBeaconService beacons;
    private final StartCountdownService countdown;
    private final Map<String, Map<UUID, RaceRun>> runsByRace = new LinkedHashMap<>();
    /** Last pass of each checkpoint index per race, for delta comparisons. */
    private final Map<String, Map<Integer, LastPass>> lastCheckpointPass = new LinkedHashMap<>();
    /**
     * Racers who jumped the start in the current start→stop cycle. The
     * penalty applies to every run they make until the cycle's state resets
     * (stage stop/setup/reset/race deletion) — see {@link #clearRace} and
     * {@link #racesChanged}.
     */
    private final Map<String, Set<UUID>> jumpedStartByRace = new LinkedHashMap<>();

    private record LastPass(UUID racerId, long offsetMillis) {
    }

    @Inject
    public RaceRunService(RaceManager races,
                          ActiveRunsRepository activeRuns,
                          ResultsRepository results,
                          Messages messages,
                          org.bukkit.plugin.java.JavaPlugin plugin,
                          CheckpointBeaconService beacons,
                          StartCountdownService countdown) {
        this.races = races;
        this.activeRuns = activeRuns;
        this.results = results;
        this.messages = messages;
        this.plugin = plugin;
        this.beacons = beacons;
        this.countdown = countdown;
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
        // Crossing the start line before "GO!" starts the run with a penalty
        // that sticks to all of the racer's runs in this start→stop cycle
        // (movement is never blocked).
        boolean jumped = jumpedStartByRace.getOrDefault(race.id(), Set.of()).contains(racerId);
        boolean penalized = jumped || countdown.isCountingDown(race.id());
        if (penalized) {
            jumpedStartByRace.computeIfAbsent(race.id(), k -> new LinkedHashSet<>()).add(racerId);
        }
        if (!jumped) {
            countdown.markStarted(race.id(), racerId);
        }
        RaceRun started = new RaceRun(racerId, racerName, now,
            penalized ? StartCountdownService.PENALTY_MILLIS : 0L);
        runsByRace.computeIfAbsent(race.id(), k -> new LinkedHashMap<>()).put(racerId, started);
        beacons.onRunStarted(race, racerId);
        broadcast(race, penalized ? "run_started_penalized" : "run_started",
            "{player}", racerName,
            "{penalty}", TimeFormat.format(StartCountdownService.PENALTY_MILLIS));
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
        beacons.onCheckpointPassed(race, racerId, marker.index());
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
        beacons.onRunFinished(race, run.racerId());
        broadcast(race, "run_finished",
            "{player}", racerName,
            "{time}", TimeFormat.format(time));
        flushRaceAsync(race.id());
    }

    private List<RunResult> appendResult(String raceId, RunResult result) {
        List<RunResult> existing = new ArrayList<>(results.load(raceId));
        existing.add(result);
        return existing;
    }

    public void cancelRun(String raceId, UUID racerId) {
        Map<UUID, RaceRun> byRacer = runsByRace.get(raceId);
        if (byRacer != null && byRacer.remove(racerId) != null) {
            // Converge persistence immediately so a crash cannot resurrect
            // the cancelled run from the last periodic flush.
            flushRaceAsync(raceId);
        }
        beacons.clear(raceId, racerId);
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
        jumpedStartByRace.remove(raceId);
        beacons.clearRace(raceId);
    }

    /**
     * Race definitions changed (race deleted): drop all per-race state of
     * races that no longer exist, including active runs and jump penalties.
     */
    public void racesChanged(Map<String, RaceDefinition> all) {
        runsByRace.keySet().retainAll(all.keySet());
        lastCheckpointPass.keySet().retainAll(all.keySet());
        jumpedStartByRace.keySet().retainAll(all.keySet());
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

    /**
     * Run events reach only the race's registered racers — never the whole
     * server. The message is resolved once and sent to each online racer.
     */
    private void broadcast(RaceDefinition race, String key, String... placeholders) {
        String[] args = new String[placeholders.length + 2];
        args[0] = "{race}";
        args[1] = race.name();
        System.arraycopy(placeholders, 0, args, 2, placeholders.length);
        Component message = messages.format(key, args);
        for (RacerEntry racer : race.racers()) {
            Player player = Bukkit.getPlayer(racer.playerId());
            if (player != null) {
                player.sendMessage(message);
            }
        }
    }
}
