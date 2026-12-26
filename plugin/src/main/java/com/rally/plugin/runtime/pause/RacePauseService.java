package com.rally.plugin.runtime.pause;

import com.rally.core.model.RaceDefinition;
import com.rally.core.model.RaceRun;
import com.rally.core.model.RaceStage;
import com.rally.core.model.RacerEntry;
import com.rally.plugin.runtime.Messages;
import com.rally.plugin.runtime.RaceManager;
import com.rally.plugin.runtime.display.StartCountdownService;
import com.rally.plugin.runtime.run.RaceRunService;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Race pause: a racer losing their connection mid-race (crash or timeout —
 * never a manual disconnect) freezes the race. Movement of the remaining
 * racers is pinned (camera stays free) and the run clocks are stopped by
 * remembering the pause instant; on resume the elapsed pause time is
 * shifted out of every run, so nobody loses or gains a millisecond.
 *
 * Resume runs the same 10s title countdown as the race start (movement
 * stays frozen until GO) and is triggered by the race owner via
 * {@code /rally continue} or automatically once every registered racer is
 * back online and loaded. All state is memory-only: after a restart the
 * stage compensation drops the pause back to READY.
 */
@Singleton
public final class RacePauseService {

    private final RaceManager races;
    private final RaceRunService runs;
    private final StartCountdownService countdown;
    private final Messages messages;
    private final JavaPlugin plugin;

    /** Pause instant per race — the frozen clock position. */
    private final Map<String, Long> pausedAtByRace = new LinkedHashMap<>();
    /** Frozen racer ids per race, and the flat reverse lookup for hot paths. */
    private final Map<String, Set<UUID>> frozenByRace = new LinkedHashMap<>();
    private final Set<UUID> frozenRacers = ConcurrentHashMap.newKeySet();

    @Inject
    public RacePauseService(RaceManager races,
                            RaceRunService runs,
                            StartCountdownService countdown,
                            Messages messages,
                            JavaPlugin plugin) {
        this.races = races;
        this.runs = runs;
        this.countdown = countdown;
        this.messages = messages;
        this.plugin = plugin;
    }

    /** Freezes a RUNNING race because {@code racerName} lost connection. */
    public void pause(RaceDefinition race, String racerName) {
        if (race.stage() != RaceStage.RUNNING || pausedAtByRace.containsKey(race.id())) {
            return;
        }
        pausedAtByRace.put(race.id(), System.currentTimeMillis());
        countdown.cancelCountdown(race.id()); // a mid-countdown crash stops the countdown too
        Set<UUID> frozen = new LinkedHashSet<>();
        for (RacerEntry racer : race.racers()) {
            frozen.add(racer.playerId());
        }
        frozenByRace.put(race.id(), frozen);
        frozenRacers.addAll(frozen);
        race.setStage(RaceStage.PAUSED);
        races.save(race);
        broadcastToRacers(race, "race_paused", "{player}", racerName);
    }

    public boolean isPaused(String raceId) {
        return pausedAtByRace.containsKey(raceId);
    }

    /** Cheap guard for movement events: anything frozen at all. */
    public boolean hasFrozenRacers() {
        return !frozenRacers.isEmpty();
    }

    public boolean isFrozen(UUID playerId) {
        return frozenRacers.contains(playerId);
    }

    /** True when every registered racer of the race is online. */
    public boolean allRacersOnline(RaceDefinition race) {
        if (race.racers().isEmpty()) {
            return false;
        }
        for (RacerEntry racer : race.racers()) {
            Player player = Bukkit.getPlayer(racer.playerId());
            if (player == null || !player.isOnline()) {
                return false;
            }
        }
        return true;
    }

    /** Starts the resume countdown; false when the race is not paused or
     * another race holds the single RUNNING slot. */
    public boolean beginResume(RaceDefinition race) {
        if (race.stage() != RaceStage.PAUSED || countdown.hasActiveCountdown(race.id())) {
            return false;
        }
        if (races.runningRace() != null) {
            broadcastToRacers(race, "race_resume_blocked",
                "{other}", races.runningRace().name());
            return false;
        }
        countdown.startResumeCountdown(race, () -> finishResume(race.id()));
        broadcastToRacers(race, "race_resuming");
        return true;
    }

    /** GO of the resume countdown: unfreeze, shift the pause out of the clocks. */
    private void finishResume(String raceId) {
        RaceDefinition race = races.get(raceId).orElse(null);
        Long pausedAt = pausedAtByRace.get(raceId);
        if (race == null || pausedAt == null || race.stage() != RaceStage.PAUSED) {
            pausedAtByRace.remove(raceId);
            unfreeze(raceId);
            return;
        }
        // The single-RUNNING-slot rule also holds for resumes: if another
        // race started while we were paused/frozen, stay paused with the
        // clock pinned at the original instant and wait for a free slot.
        if (!races.activate(race.id())) {
            broadcastToRacers(race, "race_resume_blocked",
                "{other}", races.runningRace() == null ? "?" : races.runningRace().name());
            return;
        }
        pausedAtByRace.remove(raceId);
        unfreeze(raceId);
        long pauseMillis = Math.max(0L, System.currentTimeMillis() - pausedAt);
        for (RaceRun run : runs.activeRuns(raceId)) {
            run.shiftEpochs(pauseMillis);
        }
        runs.flushRaceAsync(raceId);
        broadcastToRacers(race, "race_resumed");
    }

    /** Compensation for every transition out of PAUSED/RUNNING: no time shift. */
    public void cancelPause(String raceId) {
        pausedAtByRace.remove(raceId);
        countdown.cancelCountdown(raceId); // drops a pending resume onGo
        unfreeze(raceId);
    }

    private void unfreeze(String raceId) {
        Set<UUID> frozen = frozenByRace.remove(raceId);
        if (frozen != null) {
            frozenRacers.removeAll(frozen);
        }
    }

    private void broadcastToRacers(RaceDefinition race, String key, String... placeholders) {
        String[] args = new String[placeholders.length + 2];
        args[0] = "{race}";
        args[1] = race.name();
        System.arraycopy(placeholders, 0, args, 2, placeholders.length);
        net.kyori.adventure.text.Component message = messages.format(key, args);
        for (RacerEntry racer : race.racers()) {
            Player player = Bukkit.getPlayer(racer.playerId());
            if (player != null) {
                player.sendMessage(message);
            }
        }
    }
}
