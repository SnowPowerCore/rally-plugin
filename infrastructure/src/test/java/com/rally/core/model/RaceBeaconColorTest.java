package com.rally.core.model;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.gson.Gson;
import com.rally.infrastructure.storage.JsonRaceRepository;
import com.rally.infrastructure.storage.JsonStore;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RaceBeaconColorTest {

    private static final Logger LOG = Logger.getLogger(RaceBeaconColorTest.class.getName());

    @TempDir Path dataFolder;

    @Test
    void newRaceDefaultsToBeamOff() {
        assertThat(new RaceDefinition("a", "A").beaconColor()).isEqualTo(BeaconColor.OFF);
    }

    @Test
    void nullColorResetsToDefault() {
        RaceDefinition race = new RaceDefinition("a", "A");
        race.setBeaconColor(BeaconColor.RED);
        race.setBeaconColor(null);

        assertThat(race.beaconColor()).isEqualTo(BeaconColor.OFF);
    }

    @Test
    void colorsMapToTheVanillaTestInstanceBeamStatuses() {
        assertThat(BeaconColor.OFF.statusId()).isEqualTo("cleared");
        assertThat(BeaconColor.GRAY.statusId()).isEqualTo("running");
        assertThat(BeaconColor.GREEN.statusId()).isEqualTo("finished");
        assertThat(BeaconColor.RED.statusId()).isEqualTo("finished");
        assertThat(BeaconColor.RED.errorMarker()).isTrue();
        assertThat(BeaconColor.OFF.errorMarker()).isFalse();
        assertThat(BeaconColor.GRAY.errorMarker()).isFalse();
        assertThat(BeaconColor.GREEN.errorMarker()).isFalse();
    }

    @Test
    void colorSurvivesRepositoryRoundTrip() {
        JsonRaceRepository repository =
                new JsonRaceRepository(dataFolder, new JsonStore(new Gson(), LOG), LOG);
        RaceDefinition race = new RaceDefinition("monaco", "Monaco GP");
        race.setBeaconColor(BeaconColor.RED);

        assertThat(repository.save(race)).isTrue();

        Map<String, RaceDefinition> loaded = repository.loadAll();
        assertThat(loaded.get("monaco").beaconColor()).isEqualTo(BeaconColor.RED);
    }

    @Test
    void legacyRaceFileWithoutColorFallsBackToOff() throws Exception {
        Path raceDir = dataFolder.resolve("races/legacy");
        Files.createDirectories(raceDir);
        Files.writeString(
                raceDir.resolve("race.json"),
                "{\"id\":\"legacy\",\"name\":\"Legacy\",\"markers\":[],\"racers\":[]}");

        JsonRaceRepository repository =
                new JsonRaceRepository(dataFolder, new JsonStore(new Gson(), LOG), LOG);

        assertThat(repository.load("legacy").orElseThrow().beaconColor())
                .isEqualTo(BeaconColor.OFF);
    }
}
