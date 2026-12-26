package com.rally.plugin.runtime;

import com.google.gson.Gson;
import com.rally.core.model.RaceDefinition;
import com.rally.core.model.RaceStage;
import com.rally.infrastructure.storage.JsonRaceRepository;
import com.rally.infrastructure.storage.JsonStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.logging.Logger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The single-RUNNING-slot rule: at most one rally race may be active at a
 * time, claimed atomically through {@link RaceManager#activate}.
 */
class RaceManagerTest {

    private static final Logger LOG = Logger.getLogger(RaceManagerTest.class.getName());

    @TempDir
    Path dataFolder;

    private RaceManager manager() {
        return new RaceManager(new JsonRaceRepository(dataFolder, new JsonStore(new Gson(), LOG), LOG), LOG);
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
        // activate claims the slot from READY/PAUSED only — a RUNNING race
        // holds it; callers restart via stop→ready→start instead.
        RaceManager manager = manager();
        ready(manager, "monaco");
        assertThat(manager.activate("monaco")).isTrue();
        assertThat(manager.activate("monaco")).isFalse();
        assertThat(manager.get("monaco").orElseThrow().stage()).isEqualTo(RaceStage.RUNNING);
    }

    @Test
    void pausedRaceClaimsTheSlotOnceFree() {
        RaceManager manager = manager();
        ready(manager, "monaco");
        manager.create("spa");
        RaceDefinition paused = manager.get("spa").orElseThrow();
        paused.setStage(RaceStage.PAUSED);

        assertThat(manager.activate("monaco")).isTrue();
        assertThat(manager.activate("spa")).isFalse();

        manager.get("monaco").orElseThrow().setStage(RaceStage.READY);
        assertThat(manager.activate("spa")).isTrue();
        assertThat(paused.stage()).isEqualTo(RaceStage.RUNNING);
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
