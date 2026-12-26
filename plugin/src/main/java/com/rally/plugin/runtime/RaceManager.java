package com.rally.plugin.runtime;

import com.rally.core.model.RaceDefinition;
import com.rally.infrastructure.storage.RaceRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Logger;

/**
 * In-memory race definitions backed by the JSON repository. Owns the
 * id-normalization rule; all mutations save immediately (small files).
 */
@Singleton
public final class RaceManager {

    private final RaceRepository repository;
    private final Logger logger;
    private final Map<String, RaceDefinition> races = new LinkedHashMap<>();
    private final java.util.List<Runnable> changeListeners = new java.util.ArrayList<>();

    @Inject
    public RaceManager(RaceRepository repository, Logger logger) {
        this.repository = repository;
        this.logger = logger;
    }

    /** Fired after any definition mutation (create/delete/rename/save). */
    public void addChangeListener(Runnable listener) {
        changeListeners.add(listener);
    }

    private void fireChange() {
        for (Runnable listener : changeListeners) {
            listener.run();
        }
    }

    public void load() {
        races.clear();
        races.putAll(repository.loadAll());
        logger.info("Loaded " + races.size() + " races");
    }

    public boolean create(String name) {
        String id = normalize(name);
        if (id.isEmpty() || races.containsKey(id)) {
            return false;
        }
        RaceDefinition race = new RaceDefinition(id, name.trim());
        races.put(id, race);
        boolean saved = repository.save(race);
        if (saved) {
            fireChange();
        }
        return saved;
    }

    public boolean delete(String id) {
        String key = normalize(id);
        boolean removed = races.remove(key) != null;
        if (removed) {
            repository.delete(key);
            fireChange();
        }
        return removed;
    }

    public boolean rename(String id, String newName) {
        RaceDefinition race = races.get(normalize(id));
        if (race == null || newName == null || newName.isBlank()) {
            return false;
        }
        race.setName(newName.trim());
        boolean saved = repository.save(race);
        if (saved) {
            fireChange();
        }
        return saved;
    }

    public Optional<RaceDefinition> get(String id) {
        return Optional.ofNullable(races.get(normalize(id)));
    }

    public void save(RaceDefinition race) {
        if (repository.save(race)) {
            fireChange();
        }
    }

    public Map<String, RaceDefinition> all() {
        return Map.copyOf(races);
    }

    public static String normalize(String name) {
        return name == null ? "" : name.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_-]", "-");
    }
}
