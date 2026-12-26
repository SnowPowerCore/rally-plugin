package com.rally.infrastructure.storage;

import com.google.gson.Gson;
import com.rally.core.model.BlockRef;
import com.rally.core.model.MarkerKind;
import com.rally.core.model.MarkerLine;
import com.rally.core.model.RaceDefinition;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Map;
import java.util.logging.Logger;

import static org.assertj.core.api.Assertions.assertThat;

class JsonRaceRepositoryTest {

    private static final Logger LOG = Logger.getLogger(JsonRaceRepositoryTest.class.getName());

    @TempDir
    Path dataFolder;

    private RaceDefinition sampleRace() {
        RaceDefinition race = new RaceDefinition("monaco", "Monaco GP");
        race.setLeaderboardEnabled(true);
        race.ensureLine(MarkerKind.START, 0)
            .addBlock(new BlockRef("world", 10, 64, 20));
        MarkerLine finish = race.ensureLine(MarkerKind.FINISH, 0);
        finish.addBlock(new BlockRef("world", 200, 64, 20));
        finish.addBlock(new BlockRef("world", 200, 64, 21));
        race.ensureLine(MarkerKind.CHECKPOINT, 0)
            .addBlock(new BlockRef("world", 80, 64, 22));
        race.ensureLine(MarkerKind.CHECKPOINT, 1)
            .addBlock(new BlockRef("world", 150, 64, 22));
        return race;
    }

    @Test
    void saveThenLoadRoundTripsRaceDefinition() {
        JsonRaceRepository repository = new JsonRaceRepository(dataFolder, new JsonStore(new Gson(), LOG), LOG);
        RaceDefinition race = sampleRace();

        assertThat(repository.save(race)).isTrue();

        Map<String, RaceDefinition> loaded = repository.loadAll();
        assertThat(loaded).containsKey("monaco");
        assertThat(loaded.get("monaco"))
            .usingRecursiveComparison()
            .isEqualTo(race);
    }

    @Test
    void loadAllSkipsCorruptAndEmptyDirectories() {
        JsonRaceRepository repository = new JsonRaceRepository(dataFolder, new JsonStore(new Gson(), LOG), LOG);
        repository.save(sampleRace());

        write(dataFolder.resolve("races/broken/race.json"), "{not json");
        createDir(dataFolder.resolve("races/emptydir"));

        Map<String, RaceDefinition> loaded = repository.loadAll();
        assertThat(loaded).containsOnlyKeys("monaco");
    }

    @Test
    void invalidIdsAreRejected() {
        JsonRaceRepository repository = new JsonRaceRepository(dataFolder, new JsonStore(new Gson(), LOG), LOG);
        RaceDefinition traversal = new RaceDefinition("../evil", "Evil");

        assertThat(repository.save(traversal)).isFalse();
        assertThat(repository.load("../evil")).isEmpty();
        assertThat(repository.delete("../evil")).isFalse();
    }

    @Test
    void deleteRemovesRaceDirectory() {
        JsonRaceRepository repository = new JsonRaceRepository(dataFolder, new JsonStore(new Gson(), LOG), LOG);
        repository.save(sampleRace());

        assertThat(repository.delete("monaco")).isTrue();
        assertThat(repository.loadAll()).isEmpty();
    }

    @Test
    void checkpointLinesAreOrderedAndEmptyLinesIgnored() {
        RaceDefinition race = sampleRace();
        race.setCheckpointCount(2);
        race.ensureLine(MarkerKind.CHECKPOINT, 2); // empty line — ignored

        assertThat(race.checkpointLines())
            .extracting(MarkerLine::index)
            .containsExactly(0, 1);
        assertThat(race.activeCheckpointLines())
            .extracting(MarkerLine::index)
            .containsExactly(0, 1);
        assertThat(race.hasStartAndFinish()).isTrue();
    }

    private void write(Path file, String content) {
        try {
            java.nio.file.Files.createDirectories(file.getParent());
            java.nio.file.Files.writeString(file, content);
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private void createDir(Path dir) {
        try {
            java.nio.file.Files.createDirectories(dir);
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
