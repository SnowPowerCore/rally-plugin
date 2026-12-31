package com.rally.infrastructure.storage;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.gson.Gson;
import com.rally.core.model.RaceRun;
import com.rally.core.model.RunResult;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RunStoresTest {

    private static final Logger LOG = Logger.getLogger(RunStoresTest.class.getName());

    @TempDir Path dataFolder;

    @Test
    void activeRunsRoundTripThroughJson() {
        ActiveRunsRepository repository =
                new ActiveRunsRepository(dataFolder, new JsonStore(new Gson(), LOG));
        UUID racer = UUID.nameUUIDFromBytes("racer".getBytes());
        RaceRun run = new RaceRun(racer, "Racer", 1_000_000L);
        run.passCheckpoint(1_005_000L);
        run.passCheckpoint(1_010_000L);

        assertThat(repository.save("monaco", List.of(run))).isTrue();

        List<RaceRun> loaded = repository.load("monaco");
        assertThat(loaded).hasSize(1);
        assertThat(loaded.get(0)).usingRecursiveComparison().isEqualTo(run);
    }

    @Test
    void resultsRoundTripThroughJson() {
        ResultsRepository repository =
                new ResultsRepository(dataFolder, new JsonStore(new Gson(), LOG));
        UUID racer = UUID.nameUUIDFromBytes("racer".getBytes());
        RunResult result =
                new RunResult(
                        racer,
                        "Racer",
                        1_000_000L,
                        1_050_000L,
                        50_000L,
                        2,
                        List.of(1_005_000L, 1_010_000L));

        assertThat(repository.save("monaco", List.of(result))).isTrue();

        List<RunResult> loaded = repository.load("monaco");
        assertThat(loaded).hasSize(1);
        assertThat(loaded.get(0)).usingRecursiveComparison().isEqualTo(result);
    }

    @Test
    void clearRemovesActiveRunsFile() {
        ActiveRunsRepository repository =
                new ActiveRunsRepository(dataFolder, new JsonStore(new Gson(), LOG));
        repository.save("monaco", List.of(new RaceRun(UUID.randomUUID(), "Racer", 1L)));

        assertThat(repository.clear("monaco")).isTrue();
        assertThat(repository.load("monaco")).isEmpty();
    }

    @Test
    void missingFilesLoadAsEmptyLists() {
        ActiveRunsRepository active =
                new ActiveRunsRepository(dataFolder, new JsonStore(new Gson(), LOG));
        ResultsRepository results =
                new ResultsRepository(dataFolder, new JsonStore(new Gson(), LOG));

        assertThat(active.load("nope")).isEmpty();
        assertThat(results.load("nope")).isEmpty();
    }
}
