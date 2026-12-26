package com.rally.infrastructure.storage;

import com.rally.core.model.RaceDefinition;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Persistence for race definitions, one directory per race id.
 */
public interface RaceRepository {

    /** All races, keyed by id, in directory (alphabetical) order. */
    Map<String, RaceDefinition> loadAll();

    Optional<RaceDefinition> load(String raceId);

    boolean save(RaceDefinition race);

    boolean delete(String raceId);
}
