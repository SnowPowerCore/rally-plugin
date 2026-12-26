package com.rally.core.model;

import java.util.UUID;

/**
 * A racer registered on a race through the setup inventory.
 */
public record RacerEntry(UUID playerId, String name) {

    public RacerEntry {
        java.util.Objects.requireNonNull(playerId, "playerId");
        name = name == null ? "" : name;
    }
}
