package com.rally.plugin.runtime.display;

import com.rally.core.model.RaceDefinition;
import com.rally.core.model.RaceRun;
import com.rally.core.model.RunResult;
import com.rally.infrastructure.storage.ResultsRepository;
import com.rally.plugin.runtime.RaceManager;
import com.rally.plugin.runtime.Settings;
import com.rally.plugin.runtime.run.RaceRunService;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Single authoritative loop: renders the unified sidebar (race info, all
 * racers' one-liners, the viewer's personal section, leaderboard) at the
 * configured rate — only to the race's registered racers, never to
 * bystanders — and flushes active-run persistence periodically. The task
 * handle is stored so it can be cancelled on disable.
 */
@Singleton
public final class RaceTimingService {

    private final JavaPlugin plugin;
    private final RaceManager races;
    private final RaceRunService runs;
    private final RaceScoreboardService scoreboards;
    private final ResultsRepository results;
    private final Settings settings;

    private BukkitTask task;
    private int ticksUntilFlush;

    @Inject
    public RaceTimingService(JavaPlugin plugin,
                             RaceManager races,
                             RaceRunService runs,
                             RaceScoreboardService scoreboards,
                             ResultsRepository results,
                             Settings settings) {
        this.plugin = plugin;
        this.races = races;
        this.runs = runs;
        this.scoreboards = scoreboards;
        this.results = results;
        this.settings = settings;
    }

    public void start() {
        stop();
        ticksUntilFlush = settings.activeRunsFlushSeconds() * 20;
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick,
            settings.updatePeriodTicks(), settings.updatePeriodTicks());
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    private void tick() {
        boolean flush = false;
        if (--ticksUntilFlush <= 0) {
            ticksUntilFlush = settings.activeRunsFlushSeconds() * 20;
            flush = true;
        }

        List<Player> online = new ArrayList<>(Bukkit.getOnlinePlayers());

        for (RaceDefinition race : races.all().values()) {
            if (race.stage() != com.rally.core.model.RaceStage.RUNNING) {
                continue;
            }
            List<RaceRun> active = runs.snapshot(race.id());
            if (flush) {
                runs.flushRaceAsync(race.id());
            }
            Long bestOverall = race.isLeaderboardEnabled() ? bestOverall(race.id()) : null;
            Map<UUID, Long> bestByRacer = race.isLeaderboardEnabled() ? bestByRacer(race.id()) : Map.of();

            Map<UUID, Long> bestCheckpointOffsets = new HashMap<>();
            for (RaceRun run : active) {
                if (run.checkpointsPassed() == 0) {
                    continue;
                }
                int lastIndex = run.checkpointsPassed() - 1;
                runs.bestCheckpointOffset(race.id(), lastIndex, run.racerId())
                    .ifPresent(offset -> bestCheckpointOffsets.put(run.racerId(), offset));
            }

            for (Player player : online) {
                if (!race.isRacer(player.getUniqueId())) {
                    continue;
                }
                scoreboards.render(player, race, active, bestByRacer, bestCheckpointOffsets, bestOverall);
            }
        }
    }

    private Long bestOverall(String raceId) {
        long best = -1;
        for (RunResult result : results.load(raceId)) {
            if (best < 0 || result.finishTimeMillis() < best) {
                best = result.finishTimeMillis();
            }
        }
        return best < 0 ? null : best;
    }

    private Map<UUID, Long> bestByRacer(String raceId) {
        Map<UUID, Long> best = new HashMap<>();
        for (RunResult result : results.load(raceId)) {
            best.merge(result.racerId(), result.finishTimeMillis(), Math::min);
        }
        return best;
    }
}
