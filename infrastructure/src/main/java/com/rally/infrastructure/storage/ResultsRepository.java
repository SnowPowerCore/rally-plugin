package com.rally.infrastructure.storage;

import com.rally.core.RallyConstants;
import com.rally.core.model.RunResult;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.inject.Singleton;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Completed-run results per race: {@code races/<id>/results.json}.
 */
@Singleton
public final class ResultsRepository {

    private final Path racesDir;
    private final JsonStore json;

    @Inject
    public ResultsRepository(@Named("dataFolder") Path dataFolder, JsonStore json) {
        this.racesDir = dataFolder.resolve(RallyConstants.RACES_DIR_NAME);
        this.json = json;
    }

    public List<RunResult> load(String raceId) {
        return json.loadOrDefault(
            file(raceId),
            new com.google.gson.reflect.TypeToken<List<RunResult>>() {
            }.getType(),
            ArrayList::new
        );
    }

    public boolean save(String raceId, List<RunResult> results) {
        return json.write(file(raceId), results);
    }

    private Path file(String raceId) {
        return racesDir.resolve(raceId).resolve(RallyConstants.RACE_RESULTS_FILE_NAME);
    }
}
