package com.rally.core.model;

import com.google.gson.Gson;
import com.rally.infrastructure.storage.JsonRaceRepository;
import com.rally.infrastructure.storage.JsonStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;

import static org.assertj.core.api.Assertions.assertThat;

class RaceOwnershipTest {

    private static final Logger LOG = Logger.getLogger(RaceOwnershipTest.class.getName());
    private static final UUID OWNER = UUID.nameUUIDFromBytes("owner".getBytes());
    private static final UUID OTHER = UUID.nameUUIDFromBytes("other".getBytes());

    @TempDir
    Path dataFolder;

    @Test
    void newRaceHasNoOwner() {
        RaceDefinition race = new RaceDefinition("a", "A");
        assertThat(race.ownerUuid()).isNull();
        assertThat(race.ownerName()).isNull();
    }

    @Test
    void ownerlessRaceIsManageableByAnyone() {
        RaceDefinition race = new RaceDefinition("a", "A");
        assertThat(race.isManageableBy(OTHER, false)).isTrue();
        assertThat(race.isManageableBy(null, false)).isTrue();
        assertThat(race.isManageableBy(null, true)).isTrue();
    }

    @Test
    void ownedRaceAnswersOnlyToItsOwner() {
        RaceDefinition race = new RaceDefinition("a", "A");
        race.setOwner(OWNER, "SnowCore");

        assertThat(race.isManageableBy(OWNER, false)).isTrue();
        assertThat(race.isManageableBy(OTHER, false)).isFalse();
        assertThat(race.isManageableBy(null, false)).isFalse();
        assertThat(race.isManageableBy(null, true)).isTrue(); // console
        assertThat(race.ownerName()).isEqualTo("SnowCore");
    }

    @Test
    void ownerSurvivesRepositoryRoundTrip() {
        JsonRaceRepository repository = new JsonRaceRepository(dataFolder, new JsonStore(new Gson(), LOG), LOG);
        RaceDefinition race = new RaceDefinition("monaco", "Monaco GP");
        race.setOwner(OWNER, "SnowCore");

        assertThat(repository.save(race)).isTrue();

        Map<String, RaceDefinition> loaded = repository.loadAll();
        assertThat(loaded.get("monaco").ownerUuid()).isEqualTo(OWNER);
        assertThat(loaded.get("monaco").ownerName()).isEqualTo("SnowCore");
    }

    @Test
    void pausedStageExistsBetweenRunningAndEnded() {
        assertThat(RaceStage.PAUSED.ordinal()).isGreaterThan(RaceStage.RUNNING.ordinal());
        assertThat(RaceStage.PAUSED.ordinal()).isLessThan(RaceStage.ENDED.ordinal());
    }
}
