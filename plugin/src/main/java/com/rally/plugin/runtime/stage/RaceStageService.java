package com.rally.plugin.runtime.stage;

import com.rally.core.model.RaceDefinition;
import com.rally.core.model.RaceStage;
import com.rally.core.model.RacerEntry;
import com.rally.plugin.runtime.Messages;
import com.rally.plugin.runtime.RaceManager;
import com.rally.plugin.runtime.beacon.CheckpointBeaconService;
import com.rally.plugin.runtime.display.RaceScoreboardService;
import com.rally.plugin.runtime.display.StartCountdownService;
import com.rally.plugin.runtime.run.RaceRunService;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * Explicit stage switch with compensations: - SETUP → READY validates configuration (start + finish
 * lines, racers). - READY → RUNNING resets run state and boards, then accepts crossings. - RUNNING
 * → READY (stop) cancels active runs and clears boards. - On plugin disable/re-enable, races stuck
 * in RUNNING are reverted to READY and their runs are persisted so a restart never loses state.
 */
@Singleton
public final class RaceStageService {

    private final RaceManager races;
    private final RaceRunService runs;
    private final RaceScoreboardService scoreboards;
    private final StartCountdownService countdown;
    private final Messages messages;
    private final CheckpointBeaconService beacons;

    @Inject
    public RaceStageService(
            RaceManager races,
            RaceRunService runs,
            RaceScoreboardService scoreboards,
            StartCountdownService countdown,
            Messages messages,
            CheckpointBeaconService beacons) {
        this.races = races;
        this.runs = runs;
        this.scoreboards = scoreboards;
        this.countdown = countdown;
        this.messages = messages;
        this.beacons = beacons;
    }

    /** Validation errors for leaving SETUP, in the actor's language; null when ready. */
    public String validateForReady(Player actor, RaceDefinition race) {
        var loc = messages.forPlayer(actor);
        if (!race.hasStartAndFinish()) {
            return loc.text("stage_error_missing_lines");
        }
        if (race.racers().isEmpty()) {
            return loc.text("stage_error_no_racers");
        }
        return null;
    }

    public boolean toReady(Player actor, String raceId) {
        RaceDefinition race = races.get(raceId).orElse(null);
        if (race == null) {
            return false;
        }
        if (race.stage() != RaceStage.SETUP && race.stage() != RaceStage.RUNNING) {
            return false;
        }
        if (race.stage() == RaceStage.SETUP) {
            String error = validateForReady(actor, race);
            if (error != null) {
                if (actor != null) {
                    actor.sendMessage(
                            messages.forPlayer(actor).format("stage_not_ready", "{reason}", error));
                }
                return false;
            }
        }
        // Compensation: leaving RUNNING cancels every active run and clears boards.
        compensateStop(race);
        race.setStage(RaceStage.READY);
        races.save(race);
        broadcastStage(race, "stage_ready");
        return true;
    }

    public boolean toRunning(Player actor, String raceId) {
        RaceDefinition race = races.get(raceId).orElse(null);
        if (race == null || race.stage() != RaceStage.READY) {
            if (actor != null && race != null) {
                actor.sendMessage(
                        messages.forPlayer(actor)
                                .format(
                                        "stage_wrong_state",
                                        "{race}",
                                        race.name(),
                                        "{stage}",
                                        messages.stage(messages.localeOf(actor), race.stage())));
            }
            return false;
        }
        if (!races.activate(race.id())) {
            // Atomic single-RUNNING-slot rule: another race holds the slot.
            RaceDefinition other = races.runningRace();
            if (actor != null) {
                actor.sendMessage(
                        messages.forPlayer(actor)
                                .format(
                                        "race_already_running",
                                        "{race}",
                                        race.name(),
                                        "{other}",
                                        other == null ? "?" : other.name()));
            }
            return false;
        }
        broadcastStage(race, "stage_running");
        countdown.startCountdown(race);
        // Runs restored after a restart have no lights yet (memory-only state).
        for (var run : runs.activeRuns(race.id())) {
            beacons.resumeLighting(race, run.racerId(), run.checkpointsPassed());
        }
        return true;
    }

    /** Stop back to READY (from RUNNING) — the stop compensation. */
    public boolean stop(Player actor, String raceId) {
        RaceDefinition race = races.get(raceId).orElse(null);
        if (race == null || race.stage() != RaceStage.RUNNING) {
            return false;
        }
        compensateStop(race);
        race.setStage(RaceStage.READY);
        races.save(race);
        broadcastStage(race, "stage_stopped");
        return true;
    }

    public boolean toSetup(Player actor, String raceId) {
        RaceDefinition race = races.get(raceId).orElse(null);
        if (race == null) {
            return false;
        }
        compensateStop(race);
        race.setStage(RaceStage.SETUP);
        races.save(race);
        if (actor != null) {
            actor.sendMessage(
                    messages.forPlayer(actor).format("stage_setup", "{race}", race.name()));
        }
        return true;
    }

    /** Compensation applied at every transition out of RUNNING. */
    private void compensateStop(RaceDefinition race) {
        countdown.cancelCountdown(race.id());
        // Only racers ever hold a rally sidebar; bystanders are untouched.
        for (RacerEntry racer : race.racers()) {
            Player player = Bukkit.getPlayer(racer.playerId());
            if (player != null) {
                scoreboards.clear(player);
            }
        }
        runs.clearRace(race.id());
        runs.flushRaceAsync(race.id());
    }

    /** Stage changes reach only the race's registered racers, in their own language. */
    private void broadcastStage(RaceDefinition race, String key) {
        for (RacerEntry racer : race.racers()) {
            Player player = Bukkit.getPlayer(racer.playerId());
            if (player != null) {
                player.sendMessage(messages.forPlayer(player).format(key, "{race}", race.name()));
            }
        }
    }
}
