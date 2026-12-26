package com.rally.core.model;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class RaceStagesTest {

    @Test
    void newRaceStartsInSetup() {
        RaceDefinition race = new RaceDefinition("a", "A");
        assertThat(race.stage()).isEqualTo(RaceStage.SETUP);
        assertThat(race.checkpointCount()).isZero();
        assertThat(race.racers()).isEmpty();
        assertThat(race.isReadyToRun()).isFalse();
    }

    @Test
    void readyRequiresStartFinishAndRacers() {
        RaceDefinition race = new RaceDefinition("a", "A");
        race.ensureLine(MarkerKind.START, 0).addBlock(new BlockRef("world", 0, 64, 0));
        race.ensureLine(MarkerKind.FINISH, 0).addBlock(new BlockRef("world", 10, 64, 0));

        assertThat(race.hasStartAndFinish()).isTrue();
        assertThat(race.isReadyToRun()).isFalse(); // no racers yet

        race.addRacer(new RacerEntry(UUID.nameUUIDFromBytes("r".getBytes()), "Racer"));
        assertThat(race.isReadyToRun()).isTrue();
    }

    @Test
    void racerMembershipAndRemoval() {
        RaceDefinition race = new RaceDefinition("a", "A");
        UUID id = UUID.nameUUIDFromBytes("r".getBytes());
        assertThat(race.addRacer(new RacerEntry(id, "Racer"))).isTrue();
        assertThat(race.addRacer(new RacerEntry(id, "Racer"))).isFalse(); // duplicate
        assertThat(race.isRacer(id)).isTrue();
        assertThat(race.removeRacer(id)).isTrue();
        assertThat(race.isRacer(id)).isFalse();
    }

    @Test
    void checkpointCountConfiguresActiveLines() {
        RaceDefinition race = new RaceDefinition("a", "A");
        race.setCheckpointCount(3);
        race.ensureLine(MarkerKind.CHECKPOINT, 0).addBlock(new BlockRef("world", 1, 64, 0));
        race.ensureLine(MarkerKind.CHECKPOINT, 1).addBlock(new BlockRef("world", 2, 64, 0));
        race.ensureLine(MarkerKind.CHECKPOINT, 2).addBlock(new BlockRef("world", 3, 64, 0));
        race.ensureLine(MarkerKind.CHECKPOINT, 3).addBlock(new BlockRef("world", 4, 64, 0)); // beyond count

        assertThat(race.checkpointCount()).isEqualTo(3);
        assertThat(race.activeCheckpointLines())
            .extracting(MarkerLine::index)
            .containsExactly(0, 1, 2);
    }
}
