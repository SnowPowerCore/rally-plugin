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
    private final long startEpochMillis;
    private long finishEpochMillis = -1L;
    /** Epoch millis at which each checkpoint (by order index) was passed. */
    private final List<Long> checkpointEpochMillis = new ArrayList<>();

    public RaceRun(UUID racerId, String racerName, long startEpochMillis) {
        this.racerId = racerId;
        this.racerName = racerName;
        this.startEpochMillis = startEpochMillis;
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
        return isFinished() ? finishEpochMillis - startEpochMillis : -1L;
    }
}
