package com.rally.plugin.runtime.run;

import com.rally.core.TimeFormat;
import com.rally.core.model.RaceDefinition;
import com.rally.core.model.RaceRun;
import com.rally.core.model.RacerEntry;
import com.rally.core.model.RunResult;
import com.rally.infrastructure.storage.ActiveRunsRepository;
import com.rally.infrastructure.storage.ResultsRepository;
import com.rally.plugin.runtime.Messages;
import com.rally.plugin.runtime.RaceManager;
import com.rally.plugin.runtime.beacon.CheckpointBeaconService;
import com.rally.plugin.runtime.display.RaceScoreboardService;
import com.rally.plugin.runtime.display.StartCountdownService;
import com.rally.plugin.runtime.place.MarkerCodec;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * Owns run state: start on the start line, ordered checkpoints, finish. All mutations happen on the
 * main thread (move events); persistence snapshots are handed to async tasks by the caller.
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
    private final RaceScoreboardService scoreboards;
    private final Map<String, Map<UUID, RaceRun>> runsByRace = new LinkedHashMap<>();

    /** Best pass offset per checkpoint index per racer, for delta comparisons. */
    private final Map<String, Map<Integer, Map<UUID, Long>>> bestCheckpointPass =
            new LinkedHashMap<>();

    /**
     * Racers who jumped the start in the current start→stop cycle. The penalty applies to every run
     * they make until the cycle's state resets (stage stop/setup/reset/race deletion) — see {@link
     * #clearRace} and {@link #racesChanged}.
     */
    private final Map<String, Set<UUID>> jumpedStartByRace = new LinkedHashMap<>();

    @Inject
    public RaceRunService(
            RaceManager races,
            ActiveRunsRepository activeRuns,
            ResultsRepository results,
            Messages messages,
            org.bukkit.plugin.java.JavaPlugin plugin,
            CheckpointBeaconService beacons,
            StartCountdownService countdown,
            RaceScoreboardService scoreboards) {
        this.races = races;
        this.activeRuns = activeRuns;
        this.results = results;
        this.messages = messages;
        this.plugin = plugin;
        this.beacons = beacons;
        this.countdown = countdown;
        this.scoreboards = scoreboards;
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

    public void onCrossing(
            UUID racerId, String racerName, MarkerCodec.MarkerDescriptor marker, long epochMillis) {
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

    private void handleStart(
            RaceDefinition race,
            UUID racerId,
            String racerName,
            MarkerCodec.MarkerDescriptor marker,
            RaceRun run,
            long now) {
        if (run != null && !run.isFinished()) {
            return; // already running — re-crossing the start line is ignored
        }
        // Configured via the Race Setup inventory: when concurrent runs are
        // disallowed, a racer must wait until every active run is finished.
        if (!race.allowsConcurrentRuns()
                && !runsByRace.getOrDefault(race.id(), Map.of()).isEmpty()) {
            Player waiting = Bukkit.getPlayer(racerId);
            if (waiting != null) {
                waiting.sendMessage(
                        messages.forPlayer(waiting).format("run_blocked", "{race}", race.name()));
            }
            return;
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
        RaceRun started =
                new RaceRun(
                        racerId,
                        racerName,
                        now,
                        penalized ? StartCountdownService.PENALTY_MILLIS : 0L);
        runsByRace.computeIfAbsent(race.id(), k -> new LinkedHashMap<>()).put(racerId, started);
        beacons.onRunStarted(race, racerId);
        broadcast(
                race,
                penalized ? "run_started_penalized" : "run_started",
                "{player}",
                racerName,
                "{penalty}",
                TimeFormat.format(StartCountdownService.PENALTY_MILLIS));
    }

    private void handleCheckpoint(
            RaceDefinition race,
            UUID racerId,
            String racerName,
            MarkerCodec.MarkerDescriptor marker,
            RaceRun run,
            long now) {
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
            broadcast(
                    race,
                    "checkpoint_passed",
                    "{player}",
                    racerName,
                    "{count}",
                    String.valueOf(run.checkpointsPassed()),
                    "{total}",
                    String.valueOf(total),
                    "{time}",
                    TimeFormat.format(run.elapsedAt(now)));
        }
        // Record the pass so later racers can compare their delta against the
        // best offset at this checkpoint (their own passes never count).
        bestCheckpointPass
                .computeIfAbsent(race.id(), k -> new LinkedHashMap<>())
                .computeIfAbsent(marker.index(), k -> new LinkedHashMap<>())
                .merge(racerId, run.elapsedAt(now), Long::min);
    }

    private void handleFinish(
            RaceDefinition race,
            String racerName,
            MarkerCodec.MarkerDescriptor marker,
            RaceRun run,
            long now) {
        if (run == null || run.isFinished()) {
            return;
        }
        if (run.checkpointsPassed() < race.checkpointCount()) {
            broadcast(race, "finish_missing_checkpoints", "{player}", racerName);
            return;
        }
        run.finish(now);
        long time = run.finishTimeMillis();
        results.save(
                race.id(),
                appendResult(
                        race.id(),
                        new RunResult(
                                run.racerId(),
                                racerName,
                                run.startEpochMillis(),
                                now,
                                time,
                                run.checkpointsPassed(),
                                List.copyOf(run.checkpointEpochMillis()))));
        runsByRace.get(race.id()).remove(run.racerId());
        beacons.onRunFinished(race, run.racerId());
        broadcast(race, "run_finished", "{player}", racerName, "{time}", TimeFormat.format(time));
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
        org.bukkit.Bukkit.getScheduler()
                .runTaskAsynchronously(
                        plugin,
                        () -> {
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
        bestCheckpointPass.remove(raceId);
        jumpedStartByRace.remove(raceId);
        beacons.clearRace(raceId);
    }

    /**
     * Race definitions changed (reload after a manual deletion, or race deleted): drop all per-race
     * state of races that no longer exist — runs, best checkpoint passes, jump penalties — and
     * clear the rally sidebar of their online racers (nothing else would ever remove it).
     */
    public void racesChanged(Map<String, RaceDefinition> all) {
        for (String raceId : List.copyOf(runsByRace.keySet())) {
            if (all.containsKey(raceId)) {
                continue;
            }
            for (UUID racerId : List.copyOf(runsByRace.get(raceId).keySet())) {
                Player player = Bukkit.getPlayer(racerId);
                if (player != null) {
                    scoreboards.clear(player);
                }
            }
        }
        runsByRace.keySet().retainAll(all.keySet());
        bestCheckpointPass.keySet().retainAll(all.keySet());
        jumpedStartByRace.keySet().retainAll(all.keySet());
    }

    /**
     * Best offset any <em>other</em> racer recorded at the given checkpoint index, for delta
     * comparison; empty when the viewer is first (or alone) at that checkpoint.
     */
    public java.util.OptionalLong bestCheckpointOffset(
            String raceId, int checkpointIndex, UUID viewerId) {
        Map<Integer, Map<UUID, Long>> byIndex = bestCheckpointPass.get(raceId);
        if (byIndex == null) {
            return java.util.OptionalLong.empty();
        }
        Map<UUID, Long> byRacer = byIndex.get(checkpointIndex);
        if (byRacer == null) {
            return java.util.OptionalLong.empty();
        }
        return byRacer.entrySet().stream()
                .filter(entry -> !entry.getKey().equals(viewerId))
                .mapToLong(Map.Entry::getValue)
                .min();
    }

    /**
     * Run events reach only the race's registered racers — never the whole server. Each racer
     * receives the message in their own client language.
     */
    private void broadcast(RaceDefinition race, String key, String... placeholders) {
        String[] args = new String[placeholders.length + 2];
        args[0] = "{race}";
        args[1] = race.name();
        System.arraycopy(placeholders, 0, args, 2, placeholders.length);
        for (RacerEntry racer : race.racers()) {
            Player player = Bukkit.getPlayer(racer.playerId());
            if (player != null) {
                player.sendMessage(messages.forPlayer(player).format(key, args));
            }
        }
    }
}
