package com.rally.core.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import org.junit.jupiter.api.Test;

class BeamPlacementTest {

    private static final int MIN = -64;
    private static final int MAX_EXCLUSIVE = 320;

    /** Column probe from a set of solid-ground Y values. */
    private static java.util.function.IntPredicate solidAt(Set<Integer> solidYs) {
        return solidYs::contains;
    }

    @Test
    void flatGroundBuriesBeaconOneBelowTheMarker() {
        // Ground from the marker down to bedrock, air above.
        Set<Integer> ground = Set.of(64, 63, 62, 40, -64);

        assertThat(BeamPlacement.burialY(64, MIN, MAX_EXCLUSIVE, solidAt(ground))).isEqualTo(63);
    }

    @Test
    void markerUnderFluidBuriesIntoTheFloor() {
        // Sea floor at 30 (solid), water everywhere above, solid below.
        Set<Integer> ground = Set.of(30, 29, 28, -64);

        assertThat(BeamPlacement.burialY(30, MIN, MAX_EXCLUSIVE, solidAt(ground))).isEqualTo(29);
    }

    @Test
    void markerInsideFluidColumnFindsTheFloor() {
        // Marker block column is water down to the floor at 20.
        Set<Integer> ground = Set.of(20, 19, 18, -64);

        assertThat(BeamPlacement.burialY(30, MIN, MAX_EXCLUSIVE, solidAt(ground))).isEqualTo(19);
    }

    @Test
    void thinFloatingPlatformIsSkippedForTheTrueGround() {
        // 1-thick floating platform at 100, true ground at 60..58.
        Set<Integer> ground = Set.of(100, 60, 59, 58, -64);

        assertThat(BeamPlacement.burialY(100, MIN, MAX_EXCLUSIVE, solidAt(ground))).isEqualTo(59);
    }

    @Test
    void bridgeDeckOverARavineLandsOnTheRavineFloor() {
        // Deck slab at 80 (thin), ravine floor at 25..23, lava/air in between.
        Set<Integer> ground = Set.of(80, 25, 24, 23, -64);

        assertThat(BeamPlacement.burialY(80, MIN, MAX_EXCLUSIVE, solidAt(ground))).isEqualTo(24);
    }

    @Test
    void markerFloatingInAirScansDownToGround() {
        Set<Integer> ground = Set.of(60, 59, 58, -64);

        assertThat(BeamPlacement.burialY(90, MIN, MAX_EXCLUSIVE, solidAt(ground))).isEqualTo(59);
    }

    @Test
    void twoThickFloatingSlabIsRejectedForTheTrueGround() {
        // Slab top at 100, slab at 99, but air below — the beacon must not
        // hang under the slab; it buries into the real ground further down.
        Set<Integer> ground = Set.of(100, 99, 60, 59, 58, -64);

        assertThat(BeamPlacement.burialY(100, MIN, MAX_EXCLUSIVE, solidAt(ground))).isEqualTo(59);
    }

    @Test
    void plantAboveTheGroundIsSkipped() {
        // Marker column has a non-solid plant on top; the scan starts at the
        // marker Y and passes it through to the ground stack below.
        Set<Integer> ground = Set.of(64, 63, 62, -64);

        assertThat(BeamPlacement.burialY(65, MIN, MAX_EXCLUSIVE, solidAt(ground))).isEqualTo(63);
    }

    @Test
    void columnWithoutGroundFallsBackToWorldMinimum() {
        assertThat(BeamPlacement.burialY(64, MIN, MAX_EXCLUSIVE, y -> false)).isEqualTo(MIN);
    }

    @Test
    void markerYIsClampedToWorldBounds() {
        Set<Integer> ground = Set.of(319, 318, 317, -64);
        assertThat(BeamPlacement.burialY(10_000, MIN, MAX_EXCLUSIVE, solidAt(ground)))
                .isEqualTo(318);

        Set<Integer> floorOnly = Set.of(MIN, MIN + 1);
        assertThat(BeamPlacement.burialY(-10_000, MIN, MAX_EXCLUSIVE, solidAt(floorOnly)))
                .isEqualTo(MIN);
    }

    @Test
    void thinGroundAtWorldBottomSettlesAtMinimum() {
        // Single solid block at MIN+5, nothing solid below it.
        assertThat(BeamPlacement.burialY(MIN + 5, MIN, MAX_EXCLUSIVE, y -> y == MIN + 5))
                .isEqualTo(MIN);
    }
}
