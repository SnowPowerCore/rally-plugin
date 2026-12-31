package com.rally.infrastructure.storage;

import com.google.gson.reflect.TypeToken;
import com.rally.core.RallyConstants;
import com.rally.core.model.RaceDefinition;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.inject.Singleton;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Logger;

/** Per-race JSON files: {@code races/<id>/race.json}. */
@Singleton
public final class JsonRaceRepository implements RaceRepository {

    private static final java.lang.reflect.Type RACE_TYPE =
            new TypeToken<RaceDefinition>() {}.getType();

    private final Path racesDir;
    private final JsonStore json;
    private final Logger logger;

    @Inject
    public JsonRaceRepository(@Named("dataFolder") Path dataFolder, JsonStore json, Logger logger) {
        this.racesDir = dataFolder.resolve(RallyConstants.RACES_DIR_NAME);
        this.json = json;
        this.logger = logger;
    }

    @Override
    public Map<String, RaceDefinition> loadAll() {
        Map<String, RaceDefinition> out = new LinkedHashMap<>();
        if (!Files.isDirectory(racesDir)) {
            return out;
        }
        try (DirectoryStream<Path> dirs = Files.newDirectoryStream(racesDir, Files::isDirectory)) {
            for (Path dir : dirs) {
                RaceDefinition race = json.loadOrDefault(raceFile(dir), RACE_TYPE, () -> null);
                if (race != null && race.id() != null && !race.id().isBlank()) {
                    out.put(race.id(), race);
                }
            }
        } catch (IOException e) {
            logger.warning("Cannot list races directory: " + e.getMessage());
        }
        return out;
    }

    @Override
    public Optional<RaceDefinition> load(String raceId) {
        if (!validId(raceId)) {
            return Optional.empty();
        }
        RaceDefinition race =
                json.loadOrDefault(raceFile(racesDir.resolve(raceId)), RACE_TYPE, () -> null);
        return Optional.ofNullable(race);
    }

    @Override
    public boolean save(RaceDefinition race) {
        if (race == null || !validId(race.id())) {
            return false;
        }
        return json.write(raceFile(racesDir.resolve(race.id())), race);
    }

    @Override
    public boolean delete(String raceId) {
        if (!validId(raceId)) {
            return false;
        }
        Path dir = racesDir.resolve(raceId);
        try {
            if (Files.isDirectory(dir)) {
                try (DirectoryStream<Path> files =
                        Files.newDirectoryStream(dir, Files::isRegularFile)) {
                    for (Path file : files) {
                        json.delete(file);
                    }
                }
                return Files.deleteIfExists(dir);
            }
        } catch (IOException e) {
            logger.warning("Cannot delete race directory " + dir + ": " + e.getMessage());
        }
        return false;
    }

    private Path raceFile(Path raceDir) {
        return raceDir.resolve(RallyConstants.RACE_DEFINITION_FILE_NAME);
    }

    /** Race ids are slugs; reject traversal or empty names. */
    private boolean validId(String raceId) {
        return raceId != null && !raceId.isBlank() && raceId.matches("[a-z0-9_-]+");
    }
}
