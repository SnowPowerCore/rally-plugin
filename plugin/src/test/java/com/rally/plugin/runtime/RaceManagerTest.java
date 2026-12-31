package com.rally.plugin.runtime;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.gson.Gson;
import com.rally.core.model.RaceDefinition;
import com.rally.core.model.RaceStage;
import com.rally.infrastructure.storage.JsonRaceRepository;
import com.rally.infrastructure.storage.JsonStore;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The single-RUNNING-slot rule: at most one rally race may be active at a time, claimed atomically
 * through {@link RaceManager#activate}.
 */
class RaceManagerTest {

    private static final Logger LOG = Logger.getLogger(RaceManagerTest.class.getName());

    @TempDir Path dataFolder;

    private RaceManager manager() {
        return new RaceManager(
                new JsonRaceRepository(dataFolder, new JsonStore(new Gson(), LOG), LOG), LOG);
    }

    private static RaceDefinition ready(RaceManager manager, String id) {
        manager.create(id);
        RaceDefinition race = manager.get(id).orElseThrow();
        race.setStage(RaceStage.READY);
        return race;
    }

    @Test
    void onlyOneRaceCanBeActivated() {
        RaceManager manager = manager();
        RaceDefinition a = ready(manager, "monaco");
        RaceDefinition b = ready(manager, "spa");

        assertThat(manager.activate("monaco")).isTrue();
        assertThat(a.stage()).isEqualTo(RaceStage.RUNNING);

        assertThat(manager.activate("spa")).isFalse();
        assertThat(b.stage()).isEqualTo(RaceStage.READY); // untouched
    }

    @Test
    void runningRaceCannotBeReActivated() {
        // activate claims the slot from READY only — a RUNNING race
        // holds it; callers restart via stop→ready→start instead.
        RaceManager manager = manager();
        ready(manager, "monaco");
        assertThat(manager.activate("monaco")).isTrue();
        assertThat(manager.activate("monaco")).isFalse();
        assertThat(manager.get("monaco").orElseThrow().stage()).isEqualTo(RaceStage.RUNNING);
    }

    @Test
    void reloadDropsPhysicallyDeletedRaceAndFiresListeners() throws Exception {
        // The "delete folder + /rally reload" scenario: load() must drop the
        // race from memory and fire the change listeners exactly once, so
        // every downstream cache rebuilds against the disk state.
        RaceManager manager = manager();
        manager.create("monaco");
        manager.create("spa");
        AtomicInteger changes = new AtomicInteger();
        manager.addChangeListener(changes::incrementAndGet);

        Path monacoDir = dataFolder.resolve("races/monaco");
        try (var walk = Files.walk(monacoDir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
        }

        manager.load();

        assertThat(manager.all()).containsOnlyKeys("spa");
        assertThat(changes.get()).isEqualTo(1);
    }

    @Test
    void loadWithoutListenersIsSafe() {
        // At plugin enable the listeners are not yet registered: load must
        // simply rebuild the map without firing anything.
        RaceManager manager = manager();
        manager.create("monaco");

        manager.load();

        assertThat(manager.all()).containsOnlyKeys("monaco");
    }

    @Test
    void nextRaceClaimsTheSlotOnceFree() {
        RaceManager manager = manager();
        ready(manager, "monaco");
        ready(manager, "spa");

        assertThat(manager.activate("monaco")).isTrue();
        assertThat(manager.activate("spa")).isFalse();

        manager.get("monaco").orElseThrow().setStage(RaceStage.READY);
        assertThat(manager.activate("spa")).isTrue();
    }

    @Test
    void nonStartableStagesAreRejected() {
        RaceManager manager = manager();
        manager.create("monaco"); // SETUP

        assertThat(manager.activate("monaco")).isFalse();
        assertThat(manager.get("monaco").orElseThrow().stage()).isEqualTo(RaceStage.SETUP);
    }

    @Test
    void unknownRaceIsRejected() {
        assertThat(manager().activate("ghost")).isFalse();
    }

    @Test
    void runningRaceFindsTheActiveRaceOrNull() {
        RaceManager manager = manager();
        assertThat(manager.runningRace()).isNull();
        ready(manager, "monaco");
        assertThat(manager.activate("monaco")).isTrue();
        assertThat(manager.runningRace().id()).isEqualTo("monaco");
    }
}
