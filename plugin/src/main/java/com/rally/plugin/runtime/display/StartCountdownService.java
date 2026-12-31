package com.rally.plugin.runtime.display;

import com.rally.core.model.RaceDefinition;
import com.rally.core.model.RacerEntry;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

/**
 * Functional 10-second start countdown shown as big screen-center titles. Racers are never blocked:
 * they may move freely and even cross the start line early — an early start begins the run with a
 * {@link #PENALTY_MILLIS} penalty added to the finish time (see {@code
 * RaceRunService#handleStart}). Countdown tasks are tracked per race and cancelled by stage-change
 * compensation, so a stopped race never shows a stray "GO!".
 */
@Singleton
public final class StartCountdownService {

    /** Penalty for crossing the start line before the countdown ends. */
    public static final long PENALTY_MILLIS = 5_000L;

    private final JavaPlugin plugin;
    private final com.rally.plugin.runtime.Messages messages;

    /** Races currently counting down (early starts are penalized). */
    private final Set<String> countingDown = ConcurrentHashMap.newKeySet();

    /** Racers who already jumped the start per race; they stop seeing the countdown. */
    private final Map<String, Set<UUID>> startedByRace = new ConcurrentHashMap<>();

    /** Active countdown task per race id, cancelled on GO or compensation. */
    private final Map<String, BukkitTask> tasksByRace = new ConcurrentHashMap<>();

    @Inject
    public StartCountdownService(JavaPlugin plugin, com.rally.plugin.runtime.Messages messages) {
        this.plugin = plugin;
        this.messages = messages;
    }

    /** True while the race's start countdown is still running (before "GO!"). */
    public boolean isCountingDown(String raceId) {
        return countingDown.contains(raceId);
    }

    /** A racer crossed the start line early: stop showing them the countdown. */
    public void markStarted(String raceId, UUID racerId) {
        Set<UUID> started = startedByRace.get(raceId);
        if (started != null) {
            started.add(racerId);
        }
    }

    public void startCountdown(RaceDefinition race) {
        countingDown.add(race.id());
        startedByRace.put(race.id(), ConcurrentHashMap.newKeySet());
        var taskRef =
                new Object() {
                    BukkitTask task;
                };
        taskRef.task =
                Bukkit.getScheduler()
                        .runTaskTimer(
                                plugin,
                                new Runnable() {
                                    int secondsLeft = 10;

                                    @Override
                                    public void run() {
                                        if (secondsLeft <= 0) {
                                            // Capture the skip set before cancelling:
                                            // cancelCountdown
                                            // clears it, and the false starters must not see "GO!".
                                            Set<UUID> started = startedByRace.get(race.id());
                                            cancelCountdown(race.id());
                                            broadcastTitle(
                                                    race,
                                                    started,
                                                    Component.text("GO!"),
                                                    "countdown_go_subtitle");
                                            return;
                                        }
                                        broadcastTitle(
                                                race,
                                                startedByRace.get(race.id()),
                                                Component.text(String.valueOf(secondsLeft)),
                                                "countdown_subtitle");
                                        secondsLeft--;
                                    }
                                },
                                0L,
                                20L);
        BukkitTask previous = tasksByRace.put(race.id(), taskRef.task);
        if (previous != null) {
            previous.cancel();
        }
    }

    /** Compensation: cancel the race's countdown without waiting for "GO". */
    public void cancelCountdown(String raceId) {
        countingDown.remove(raceId);
        startedByRace.remove(raceId);
        BukkitTask task = tasksByRace.remove(raceId);
        if (task != null) {
            task.cancel();
        }
    }

    /**
     * Definitions changed (reload of a manually deleted race): countdowns of races that no longer
     * exist end immediately.
     */
    public void racesChanged(Map<String, RaceDefinition> all) {
        for (String raceId : List.copyOf(tasksByRace.keySet())) {
            if (!all.containsKey(raceId)) {
                cancelCountdown(raceId);
            }
        }
    }

    /**
     * Titles reach only the race's registered racers, minus the skip set (racers who already
     * crossed the start line during a start countdown); the subtitle is resolved per racer in their
     * own client language.
     */
    private void broadcastTitle(
            RaceDefinition race, Set<UUID> started, Component main, String subtitleKey) {
        for (RacerEntry racer : race.racers()) {
            if (started != null && started.contains(racer.playerId())) {
                continue;
            }
            Player player = Bukkit.getPlayer(racer.playerId());
            if (player == null) {
                continue;
            }
            var loc = messages.forPlayer(player);
            Title title =
                    Title.title(
                            main,
                            loc.format(subtitleKey, "{race}", race.name()),
                            Title.Times.times(
                                    Duration.ofMillis(100),
                                    Duration.ofMillis(900),
                                    Duration.ofMillis(200)));
            player.showTitle(title);
        }
    }
}
