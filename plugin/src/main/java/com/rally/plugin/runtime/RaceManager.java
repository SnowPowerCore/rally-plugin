package com.rally.plugin.runtime;

import com.rally.core.model.RaceDefinition;
import com.rally.core.model.RaceStage;
import com.rally.infrastructure.storage.RaceRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Logger;

/**
 * In-memory race definitions backed by the JSON repository. Owns the id-normalization rule; all
 * mutations save immediately (small files).
 */
@Singleton
public final class RaceManager {

    private final RaceRepository repository;
    private final Logger logger;
    private final Map<String, RaceDefinition> races = new LinkedHashMap<>();
    private final java.util.List<Runnable> changeListeners = new java.util.ArrayList<>();
    private final java.util.List<java.util.function.Consumer<RaceDefinition>> deleteListeners =
            new java.util.ArrayList<>();

    @Inject
    public RaceManager(RaceRepository repository, Logger logger) {
        this.repository = repository;
        this.logger = logger;
    }

    /** Fired after any definition mutation (create/delete/rename/save). */
    public void addChangeListener(Runnable listener) {
        changeListeners.add(listener);
    }

    /**
     * Fired after a race was deleted, receiving the removed definition. After the change listeners
     * have dropped their per-race state, this is the only place that can still compensate state
     * keyed by the definition itself (its racers' sidebars, its countdown task, its persisted
     * runs).
     */
    public void addDeleteListener(java.util.function.Consumer<RaceDefinition> listener) {
        deleteListeners.add(listener);
    }

    private void fireChange() {
        for (Runnable listener : changeListeners) {
            listener.run();
        }
    }

    /**
     * Re-reads every race definition from disk and fires the change listeners, so all downstream
     * caches (crossing index, beacon lights, run state, countdowns) rebuild against exactly what is
     * on disk. A race whose folder was removed outside the plugin is therefore dropped from memory
     * cleanly on the next load — including a manual deletion plus {@code /rally reload}. At plugin
     * enable the listeners are not yet registered, making the fire a no-op there.
     */
    public void load() {
        races.clear();
        races.putAll(repository.loadAll());
        logger.info("Loaded " + races.size() + " races");
        fireChange();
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
        RaceDefinition race = races.get(key);
        if (race == null) {
            return false;
        }
        races.remove(key);
        repository.delete(key);
        fireChange();
        for (java.util.function.Consumer<RaceDefinition> listener : deleteListeners) {
            listener.accept(race);
        }
        return true;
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

    /**
     * Atomically moves the race into RUNNING — the single-RUNNING-slot rule: at most one rally race
     * may be active at a time. The slot check and the stage write happen under the manager lock, so
     * two concurrent starts (command, stage button) can never both win. Only a READY race can be
     * activated; false leaves the race untouched.
     */
    public synchronized boolean activate(String raceId) {
        RaceDefinition race = races.get(normalize(raceId));
        if (race == null || race.stage() != RaceStage.READY) {
            return false;
        }
        for (RaceDefinition other : races.values()) {
            if (other != race && other.stage() == RaceStage.RUNNING) {
                return false;
            }
        }
        race.setStage(RaceStage.RUNNING);
        repository.save(race);
        fireChange();
        return true;
    }

    /** The currently RUNNING race, or null — used for denial messages. */
    public RaceDefinition runningRace() {
        for (RaceDefinition race : races.values()) {
            if (race.stage() == RaceStage.RUNNING) {
                return race;
            }
        }
        return null;
    }

    public Map<String, RaceDefinition> all() {
        return Map.copyOf(races);
    }

    public static String normalize(String name) {
        return name == null
                ? ""
                : name.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_-]", "-");
    }
}
