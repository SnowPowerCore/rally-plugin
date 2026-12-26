package com.rally.infrastructure.storage;

import com.rally.core.model.RaceRun;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RaceRunShiftTest {

    @Test
    void shiftMovesStartCheckpointsAndFinishTogether() {
        RaceRun run = new RaceRun(UUID_A, "Racer", 1_000_000L);
        run.passCheckpoint(1_010_000L);
        run.passCheckpoint(1_020_000L);
        run.finish(1_050_000L);

        run.shiftEpochs(30_000L);

        assertThat(run.startEpochMillis()).isEqualTo(1_030_000L);
        assertThat(run.checkpointEpochMillis()).containsExactly(1_040_000L, 1_050_000L);
        assertThat(run.finishEpochMillis()).isEqualTo(1_080_000L);
    }

    @Test
    void shiftKeepsElapsedTimesAndOffsetsIntact() {
        // The whole point of the pause mechanic: after shifting, elapsed and
        // finish time are exactly what they were before the pause.
        RaceRun run = new RaceRun(UUID_A, "Racer", 1_000_000L, 5_000L);
        run.passCheckpoint(1_010_000L);
        run.finish(1_050_000L);
        long elapsedBefore = run.elapsedAt(1_030_000L);
        long finishTimeBefore = run.finishTimeMillis();
        long checkpointOffsetBefore = run.checkpointEpochMillis().getFirst() - run.startEpochMillis();

        run.shiftEpochs(120_000L);

        assertThat(run.elapsedAt(1_150_000L)).isEqualTo(elapsedBefore);
        assertThat(run.finishTimeMillis()).isEqualTo(finishTimeBefore);
        assertThat(run.checkpointEpochMillis().getFirst() - run.startEpochMillis())
            .isEqualTo(checkpointOffsetBefore);
    }

    @Test
    void nonPositiveShiftIsIgnored() {
        RaceRun run = new RaceRun(UUID_A, "Racer", 1_000_000L);
        run.shiftEpochs(0L);
        run.shiftEpochs(-5_000L);
        assertThat(run.startEpochMillis()).isEqualTo(1_000_000L);
    }

    @Test
    void unfinishedRunShiftsStartOnly() {
        RaceRun run = new RaceRun(UUID_A, "Racer", 1_000_000L);
        run.passCheckpoint(1_010_000L);
        run.shiftEpochs(10_000L);
        assertThat(run.startEpochMillis()).isEqualTo(1_010_000L);
        assertThat(run.isFinished()).isFalse();
        assertThat(run.finishEpochMillis()).isEqualTo(-1L);
    }

    private static final java.util.UUID UUID_A = java.util.UUID.nameUUIDFromBytes("a".getBytes());
}
