package com.rally.core.model;

import org.bukkit.entity.EntityType;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RaceVehicleRulesTest {

    @Test
    void emptyListAllowsFootAndAnyVehicle() {
        RaceDefinition race = new RaceDefinition("a", "A");
        assertThat(race.isFootAllowed()).isTrue();
        assertThat(race.allowsAnyVehicle()).isTrue();
        assertThat(race.allowsVehicle(EntityType.PIG)).isTrue();
        assertThat(race.allowsVehicle(EntityType.ACACIA_BOAT)).isTrue();
        assertThat(race.allowsVehicle(null)).isTrue();
    }

    @Test
    void configuredListRestrictsMounts() {
        RaceDefinition race = new RaceDefinition("a", "A");
        race.addVehicle("PIG");
        race.addVehicle("minecraft:horse"); // namespaced form normalized

        assertThat(race.vehicles()).containsExactly("PIG", "HORSE");
        assertThat(race.isFootAllowed()).isFalse();
        assertThat(race.allowsVehicle(EntityType.PIG)).isTrue();
        assertThat(race.allowsVehicle(EntityType.HORSE)).isTrue();
        assertThat(race.allowsVehicle(EntityType.ACACIA_BOAT)).isFalse();
        assertThat(race.allowsVehicle(null)).isFalse();
    }

    @Test
    void duplicateAndCaseInsensitiveAddsAreRejected() {
        RaceDefinition race = new RaceDefinition("a", "A");
        assertThat(race.addVehicle("PIG")).isTrue();
        assertThat(race.addVehicle("pig")).isFalse();
        assertThat(race.addVehicle(" PIG ")).isFalse();
        assertThat(race.vehicles()).containsExactly("PIG");
    }

    @Test
    void removeAndClearRestoreUnrestrictedMode() {
        RaceDefinition race = new RaceDefinition("a", "A");
        race.addVehicle("STRIDER");
        assertThat(race.removeVehicle("strider")).isTrue();
        race.addVehicle("CAMEL");
        race.clearVehicles();
        assertThat(race.allowsAnyVehicle()).isTrue();
        assertThat(race.removeVehicle("CAMEL")).isFalse();
    }
}
