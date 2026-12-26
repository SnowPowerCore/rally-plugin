package com.rally.infrastructure.storage;

import com.rally.core.RallyConstants;
import com.rally.core.model.RaceRun;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.inject.Singleton;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Runs still in progress, flushed periodically so an interrupted server can
 * resume timing: {@code races/<id>/active.json}.
 */
@Singleton
public final class ActiveRunsRepository {

    private final Path racesDir;
    private final JsonStore json;

    @Inject
    public ActiveRunsRepository(@Named("dataFolder") Path dataFolder, JsonStore json) {
        this.racesDir = dataFolder.resolve(RallyConstants.RACES_DIR_NAME);
        this.json = json;
    }

    public List<RaceRun> load(String raceId) {
        return json.loadOrDefault(
            file(raceId),
            new com.google.gson.reflect.TypeToken<List<RaceRun>>() {
            }.getType(),
            ArrayList::new
        );
    }

    public boolean save(String raceId, List<RaceRun> runs) {
        return json.write(file(raceId), runs);
    }

    public boolean clear(String raceId) {
        return json.delete(file(raceId));
    }

    private Path file(String raceId) {
        return racesDir.resolve(raceId).resolve(RallyConstants.RACE_ACTIVE_FILE_NAME);
    }
}
