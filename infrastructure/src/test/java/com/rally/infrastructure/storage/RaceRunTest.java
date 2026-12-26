package com.rally.infrastructure.storage;

import org.junit.jupiter.api.Test;

import com.rally.core.model.RaceRun;

import static org.assertj.core.api.Assertions.assertThat;

class RaceRunTest {

    @Test
    void elapsedIsDifferenceFromStart() {
        RaceRun run = new RaceRun(UUID_A, "Racer", 1_000_000L);
        assertThat(run.elapsedAt(1_041_235L)).isEqualTo(41_235L);
        assertThat(run.elapsedAt(500_000L)).isEqualTo(-500_000L);
    }

    @Test
    void finishRecordsTimeAndFlag() {
        RaceRun run = new RaceRun(UUID_A, "Racer", 1_000_000L);
        assertThat(run.isFinished()).isFalse();
        assertThat(run.finishTimeMillis()).isEqualTo(-1L);

        run.passCheckpoint(1_010_000L);
        run.finish(1_050_000L);

        assertThat(run.isFinished()).isTrue();
        assertThat(run.finishTimeMillis()).isEqualTo(50_000L);
        assertThat(run.checkpointsPassed()).isEqualTo(1);
        assertThat(run.checkpointEpochMillis()).containsExactly(1_010_000L);
    }

    @Test
    void checkpointsPassedCountsInOrder() {
        RaceRun run = new RaceRun(UUID_A, "Racer", 1_000_000L);
        assertThat(run.checkpointsPassed()).isZero();
        run.passCheckpoint(1_001_000L);
        run.passCheckpoint(1_002_000L);
        run.passCheckpoint(1_003_000L);
        assertThat(run.checkpointsPassed()).isEqualTo(3);
    }

    @Test
    void defaultRunHasNoPenalty() {
        RaceRun run = new RaceRun(UUID_A, "Racer", 1_000_000L);
        assertThat(run.penaltyMillis()).isZero();

        run.finish(1_050_000L);
        assertThat(run.finishTimeMillis()).isEqualTo(50_000L);
    }

    @Test
    void jumpedStartPenaltyIsAddedToTheFinishTime() {
        RaceRun run = new RaceRun(UUID_A, "Racer", 1_000_000L, 5_000L);
        assertThat(run.penaltyMillis()).isEqualTo(5_000L);

        // Live elapsed time stays raw; only the finish time carries the penalty.
        assertThat(run.elapsedAt(1_030_000L)).isEqualTo(30_000L);

        run.finish(1_050_000L);
        assertThat(run.finishTimeMillis()).isEqualTo(55_000L);
    }

    private static final java.util.UUID UUID_A = java.util.UUID.nameUUIDFromBytes("a".getBytes());
}
