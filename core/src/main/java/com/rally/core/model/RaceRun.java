package com.rally.core.model;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * One racer's run in progress or completed. Timestamps are epoch millis so
 * state survives server restarts; in-session precision uses
 * {@code System.nanoTime()} at the point of measurement and is converted to
 * millis offsets.
 */
public final class RaceRun {

    private final UUID racerId;
    private final String racerName;
    private long startEpochMillis;
    private long finishEpochMillis = -1L;
    /** Epoch millis at which each checkpoint (by order index) was passed. */
    private final List<Long> checkpointEpochMillis = new ArrayList<>();
    /** Penalty added to the finish time (jumped the start line pre-GO). */
    private final long penaltyMillis;

    public RaceRun(UUID racerId, String racerName, long startEpochMillis) {
        this(racerId, racerName, startEpochMillis, 0L);
    }

    public RaceRun(UUID racerId, String racerName, long startEpochMillis, long penaltyMillis) {
        this.racerId = racerId;
        this.racerName = racerName;
        this.startEpochMillis = startEpochMillis;
        this.penaltyMillis = Math.max(0L, penaltyMillis);
    }

    public UUID racerId() {
        return racerId;
    }

    public String racerName() {
        return racerName;
    }

    public long startEpochMillis() {
        return startEpochMillis;
    }

    public long penaltyMillis() {
        return penaltyMillis;
    }

    public long finishEpochMillis() {
        return finishEpochMillis;
    }

    public boolean isFinished() {
        return finishEpochMillis > 0;
    }

    public List<Long> checkpointEpochMillis() {
        return checkpointEpochMillis;
    }

    public int checkpointsPassed() {
        return checkpointEpochMillis.size();
    }

    public void passCheckpoint(long epochMillis) {
        checkpointEpochMillis.add(epochMillis);
    }

    public void finish(long epochMillis) {
        this.finishEpochMillis = epochMillis;
    }

    /** Elapsed milliseconds at the given epoch millis; negative if before start. */
    public long elapsedAt(long epochMillis) {
        return epochMillis - startEpochMillis;
    }

    public long finishTimeMillis() {
        return isFinished() ? finishEpochMillis - startEpochMillis + penaltyMillis : -1L;
    }

    /**
     * Moves every recorded timestamp (start, checkpoints, finish) forward by
     * {@code deltaMillis} — the race-pause mechanic: elapsed times and
     * offsets stay exactly as they were when the clock stopped.
     */
    public void shiftEpochs(long deltaMillis) {
        if (deltaMillis <= 0L) {
            return;
        }
        startEpochMillis += deltaMillis;
        checkpointEpochMillis.replaceAll(millis -> millis + deltaMillis);
        if (finishEpochMillis > 0L) {
            finishEpochMillis += deltaMillis;
        }
    }
}
