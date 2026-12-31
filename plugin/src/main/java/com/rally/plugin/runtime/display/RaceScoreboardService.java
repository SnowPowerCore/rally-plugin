package com.rally.plugin.runtime.display;

import com.rally.core.TimeFormat;
import com.rally.core.model.RaceDefinition;
import com.rally.core.model.RaceRun;
import com.rally.core.model.RunResult;
import com.rally.plugin.runtime.Medals;
import com.rally.plugin.runtime.Messages;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;

/**
 * Per-participant sidebar, in sections: 1. race info (name in the title, stage, running/total
 * racers) 2. one-liner statistics of every current racer (checkpoint ticks + time) 3. personal
 * section for the viewer while running: live time, best time, signed delta against the best other
 * racer at the last checkpoint 4. finished racers, fastest first, filling whatever rows remain —
 * with few finishers everyone fits, with many the fastest are shown The objective is unregistered
 * before re-render so updates never collide.
 */
@Singleton
public final class RaceScoreboardService {

    private static final String OBJECTIVE_NAME = "rally";
    private static final int MAX_SCORE = 15;

    private final Messages messages;
    private final com.rally.plugin.runtime.Settings settings;

    /** Players moved off the shared main scoreboard onto a per-player board. */
    private final Set<UUID> swapped = new HashSet<>();

    @Inject
    public RaceScoreboardService(Messages messages, com.rally.plugin.runtime.Settings settings) {
        this.messages = messages;
        this.settings = settings;
    }

    /**
     * Renders the race sidebar for one viewer. Callers must only invoke this for the race's
     * registered racers — bystanders are never rendered to.
     *
     * @param finished finished runs sorted by finish time, fastest first
     * @param bestCheckpointOffsets for the viewer's last passed checkpoint: the best offset
     *     (run-relative ms) any other racer recorded at that checkpoint; absent when the viewer is
     *     first there
     */
    public void render(
            Player player,
            RaceDefinition race,
            List<RaceRun> activeRuns,
            Map<UUID, Long> bestByRacer,
            Map<UUID, Long> bestCheckpointOffsets,
            List<RunResult> finished) {
        if (!online(player)) {
            return;
        }
        var loc = messages.forPlayer(player);
        Objective objective = freshObjective(player, race, loc);
        if (objective == null) {
            return;
        }

        int score = MAX_SCORE;
        UUID viewerId = player.getUniqueId();
        RaceRun ownRun = null;
        for (RaceRun run : activeRuns) {
            if (run.racerId().equals(viewerId)) {
                ownRun = run;
                break;
            }
        }

        // Section 1: race info. Viewers without a personal section keep the
        // separator under it, so the one-liners / finished list read apart.
        set(objective, line(loc, "sb_stage_line", "{stage}", loc.stage(race.stage())), score--);
        set(
                objective,
                line(
                        loc,
                        "sb_racers_line",
                        "{running}",
                        String.valueOf(activeRuns.size()),
                        "{total}",
                        String.valueOf(race.racers().size())),
                score--);
        if (ownRun == null && score >= 1) {
            set(objective, separator(ChatColor.GREEN), score--);
        }

        // Section 2: one-liner per running racer.
        for (RaceRun run : activeRuns) {
            if (score < 1) {
                break;
            }
            set(objective, racerLine(race, run), score--);
        }

        // Section 3: personal statistics for the viewer.
        if (ownRun != null && score >= 4) {
            set(objective, separator(ChatColor.YELLOW), score--);
            set(
                    objective,
                    line(
                            loc,
                            "sb_checkpoints_line",
                            "{passed}",
                            String.valueOf(ownRun.checkpointsPassed()),
                            "{total}",
                            String.valueOf(race.checkpointCount())),
                    score--);
            long live =
                    ownRun.isFinished()
                            ? ownRun.finishTimeMillis()
                            : ownRun.elapsedAt(System.currentTimeMillis());
            set(objective, line(loc, "sb_time_line", "{time}", TimeFormat.format(live)), score--);
            Long best = bestByRacer.get(viewerId);
            if (best != null) {
                set(
                        objective,
                        line(loc, "sb_best_line", "{time}", TimeFormat.format(best)),
                        score--);
            }
            Long bestCheckpoint = bestCheckpointOffsets.get(viewerId);
            if (bestCheckpoint != null) {
                int lastIndex = ownRun.checkpointsPassed() - 1;
                if (lastIndex >= 0) {
                    long ownOffset =
                            ownRun.checkpointEpochMillis().get(lastIndex)
                                    - ownRun.startEpochMillis();
                    long delta = ownOffset - bestCheckpoint;
                    set(objective, deltaLine(loc, delta), score--);
                }
            }
        }

        // Section 4: finished racers, fastest first. The row budget left by
        // the sections above decides how many are shown — when every racer
        // has finished and fits, all attended racers appear. A racer that is
        // currently running gets a separator before it, so the finished list
        // does not blend into their personal stats.
        if (!finished.isEmpty() && score >= (ownRun != null ? 3 : 2)) {
            if (ownRun != null) {
                set(objective, separator(ChatColor.AQUA), score--);
            }
            set(objective, line(loc, "sb_finished_header"), score--);
            int rank = 1;
            for (RunResult result : finished) {
                if (score < 1) {
                    break;
                }
                set(
                        objective,
                        line(
                                loc,
                                "sb_finished_entry",
                                "{medal}",
                                Medals.of(rank++),
                                "{player}",
                                result.racerName(),
                                "{time}",
                                TimeFormat.format(result.finishTimeMillis())),
                        score--);
            }
        }
    }

    private String racerLine(RaceDefinition race, RaceRun run) {
        int total = race.checkpointCount();
        int passed = run.checkpointsPassed();
        int slots = settings.scoreboardTickSlots();
        StringBuilder ticks = new StringBuilder();
        if (total <= slots) {
            appendTicks(ticks, 0, total, passed);
        } else if (total - passed < slots) {
            // Tail: shifting is over — the strip freezes on the last slots
            // and fills up in place, the in-progress arrow-circle pair moving
            // leftwards through it until every checkpoint is ticked.
            appendTicks(ticks, Math.max(0, total - slots), total, passed);
        } else {
            // Left-anchored sliding window: passed ticks pile up on the left
            // while the in-progress arrow-circle pair rides the right edge;
            // when it would fall off, the strip shifts one slot per pass.
            int windowStart = Math.max(0, Math.min(passed - (slots - 1), total - slots));
            appendTicks(ticks, windowStart, windowStart + slots, passed);
        }
        long live = run.elapsedAt(System.currentTimeMillis());
        return ChatColor.YELLOW
                + run.racerName()
                + ChatColor.GRAY
                + " "
                + ticks
                + " "
                + ChatColor.WHITE
                + TimeFormat.format(live);
    }

    private void appendTicks(StringBuilder ticks, int from, int end, int passed) {
        for (int i = from; i < end; i++) {
            if (i < passed) {
                ticks.append(ChatColor.GREEN).append("✔");
            } else if (i == passed) {
                // In progress: the arrow points at its circle, never replaces it.
                ticks.append(ChatColor.YELLOW).append("▸").append(ChatColor.DARK_GRAY).append("○");
            } else {
                ticks.append(ChatColor.DARK_GRAY).append("○");
            }
        }
    }

    private String deltaLine(Messages.Localized loc, long deltaMillis) {
        boolean faster = deltaMillis < 0;
        return ChatColor.translateAlternateColorCodes(
                '&',
                loc.text(
                        faster ? "sb_delta_better" : "sb_delta_worse",
                        "{time}",
                        TimeFormat.format(Math.abs(deltaMillis))));
    }

    /**
     * Sidebar separators, unique per call site yet visually identical: a scoreboard entry is keyed
     * by its text, so two separators with the same string collapse into one entry (the last score
     * wins and the line "teleports"). The leading color code is immediately overridden by the dark
     * gray, rendering nothing, but makes each string distinct.
     */
    private static String separator(ChatColor unique) {
        return unique.toString() + ChatColor.DARK_GRAY + "------------";
    }

    /**
     * Objectives and display slots are properties of the Scoreboard object, not of the player:
     * painting the shared main scoreboard would show the race sidebar to every online player.
     * Players on the main scoreboard are therefore moved onto a dedicated per-player board for the
     * race; players already carrying another plugin's board keep it (the rally objective is
     * registered there and the sidebar slot claimed for the race's duration).
     */
    private Objective freshObjective(Player player, RaceDefinition race, Messages.Localized loc) {
        var manager = Bukkit.getScoreboardManager();
        Scoreboard scoreboard = player.getScoreboard();
        if (scoreboard == manager.getMainScoreboard()) {
            scoreboard = manager.getNewScoreboard();
            player.setScoreboard(scoreboard);
            swapped.add(player.getUniqueId());
        }
        Objective existing = scoreboard.getObjective(OBJECTIVE_NAME);
        if (existing != null) {
            existing.unregister();
        }
        Objective objective =
                scoreboard.registerNewObjective(
                        OBJECTIVE_NAME, "dummy", loc.format("sb_title", "{race}", race.name()));
        objective.setDisplaySlot(DisplaySlot.SIDEBAR);
        return objective;
    }

    public void clear(Player player) {
        if (player != null && player.isOnline()) {
            Scoreboard scoreboard = player.getScoreboard();
            Objective existing = scoreboard.getObjective(OBJECTIVE_NAME);
            if (existing != null) {
                existing.unregister();
            }
            restoreMainWhenOurs(player, scoreboard);
        }
    }

    /** Disable/reload/deletion compensation: drop the rally sidebar everywhere. */
    public void clearAllOnline() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            clear(player);
        }
    }

    /** Hands swapped players back the main scoreboard once our board is empty. */
    private void restoreMainWhenOurs(Player player, Scoreboard scoreboard) {
        var manager = Bukkit.getScoreboardManager();
        if (swapped.remove(player.getUniqueId())
                && scoreboard != manager.getMainScoreboard()
                && scoreboard.getObjectives().isEmpty()) {
            player.setScoreboard(manager.getMainScoreboard());
        }
    }

    private boolean online(Player player) {
        return player != null && player.isOnline();
    }

    private void set(Objective objective, String entry, int score) {
        if (entry.isEmpty()) {
            entry = ChatColor.RESET + " ";
        }
        if (entry.length() > 40) {
            entry = entry.substring(0, 40);
        }
        objective.getScore(entry).setScore(score);
    }

    private String line(Messages.Localized loc, String key, String... placeholders) {
        return ChatColor.translateAlternateColorCodes('&', loc.text(key, placeholders));
    }
}
