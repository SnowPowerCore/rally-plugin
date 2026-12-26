package com.rally.plugin.runtime.display;

import com.rally.core.model.RaceDefinition;
import com.rally.core.model.RacerEntry;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Functional 10-second start countdown shown as big screen-center titles.
 * Racers are never blocked: they may move freely and even cross the start
 * line early — an early start begins the run with a {@link #PENALTY_MILLIS}
 * penalty added to the finish time (see {@code RaceRunService#handleStart}).
 * Countdown tasks are tracked per race and cancelled by stage-change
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
    /** Resume completions: executed at GO, dropped on compensation. */
    private final Map<String, Runnable> onGoByRace = new ConcurrentHashMap<>();

    @Inject
    public StartCountdownService(JavaPlugin plugin, com.rally.plugin.runtime.Messages messages) {
        this.plugin = plugin;
        this.messages = messages;
    }

    /** True while the race's start countdown is still running (before "GO!"). */
    public boolean isCountingDown(String raceId) {
        return countingDown.contains(raceId);
    }

    /** True while any countdown (start or resume) is in flight for the race. */
    public boolean hasActiveCountdown(String raceId) {
        return countingDown.contains(raceId) || tasksByRace.containsKey(raceId);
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
        startTitles(race, subtitle(race, "countdown_subtitle"), null);
    }

    /**
     * Pause-resume countdown: same 10s titles to every registered racer (no
     * started-racer filtering — everyone is mid-race), no jump-penalty
     * window; {@code onGo} runs at GO (never on compensation).
     */
    public void startResumeCountdown(RaceDefinition race, Runnable onGo) {
        onGoByRace.put(race.id(), onGo);
        startTitles(race, subtitle(race, "resume_subtitle"), onGo);
    }

    private net.kyori.adventure.text.Component subtitle(RaceDefinition race, String key) {
        return messages.format(key, "{race}", race.name());
    }

    /** Shared countdown task; {@code onGo} non-null marks a resume countdown. */
    private void startTitles(RaceDefinition race, net.kyori.adventure.text.Component subtitle, Runnable onGo) {
        var taskRef = new Object() {
            BukkitTask task;
        };
        taskRef.task = Bukkit.getScheduler().runTaskTimer(plugin, new Runnable() {
            int secondsLeft = 10;

            @Override
            public void run() {
                if (secondsLeft <= 0) {
                    // Capture the skip set before cancelling: cancelCountdown
                    // clears it, and the false starters must not see "GO!".
                    Set<UUID> started = startedByRace.get(race.id());
                    Runnable go = onGoByRace.remove(race.id());
                    cancelCountdown(race.id());
                    broadcastTitle(race, started, Component.text("GO!"),
                        Component.text(race.name() + " has started!",
                            net.kyori.adventure.text.format.NamedTextColor.GREEN));
                    if (go != null) {
                        go.run();
                    }
                    return;
                }
                broadcastTitle(race, startedByRace.get(race.id()),
                    Component.text(String.valueOf(secondsLeft)), subtitle);
                secondsLeft--;
            }
        }, 0L, 20L);
        BukkitTask previous = tasksByRace.put(race.id(), taskRef.task);
        if (previous != null) {
            previous.cancel();
        }
    }

    /** Compensation: cancel the race's countdown without waiting for "GO". */
    public void cancelCountdown(String raceId) {
        countingDown.remove(raceId);
        startedByRace.remove(raceId);
        onGoByRace.remove(raceId); // dropped, never run on compensation
        BukkitTask task = tasksByRace.remove(raceId);
        if (task != null) {
            task.cancel();
        }
    }

    /** Titles reach only the race's registered racers, minus the skip set
     * (racers who already crossed the start line during a start countdown). */
    private void broadcastTitle(RaceDefinition race, Set<UUID> started,
                                Component main, Component subtitle) {
        Title title = Title.title(main, subtitle,
            Title.Times.times(Duration.ofMillis(100), Duration.ofMillis(900), Duration.ofMillis(200)));
        for (RacerEntry racer : race.racers()) {
            if (started != null && started.contains(racer.playerId())) {
                continue;
            }
            Player player = Bukkit.getPlayer(racer.playerId());
            if (player != null) {
                player.showTitle(title);
            }
        }
    }
}
