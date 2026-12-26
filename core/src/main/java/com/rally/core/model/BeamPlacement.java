package com.rally.core.model;

import java.util.function.IntPredicate;

/**
 * Y position of the fake beacon block in one column: the middle block of the
 * first three-block solid stack found scanning <em>down</em> from the marker
 * — solid ground covers the beacon from above, the beacon sits inside solid
 * ground and solid ground supports it from below. Anything without collision
 * (air, fluids, plants, snow layers, decorations) is skipped, so the beacon
 * is buried under real terrain or player-built platforms and can never hang
 * in air or fluid — thin grounds shallower than three blocks are passed
 * through to the next deeper ground. If a column has no such stack at all,
 * the beacon settles at the world minimum — the bedrock floor, i.e. below
 * every real ground block. The rendered beam ignores occlusion either way.
 * <p>
 * Pure primitives with a pluggable column probe — unit-testable without a
 * server.
 */
public final class BeamPlacement {

    private BeamPlacement() {
    }

    /**
     * @param markerY       Y of the marker block this column belongs to
     * @param minHeight     lowest buildable Y of the world (bedrock floor)
     * @param maxExclusive  first Y above the highest buildable (world max height)
     * @param solidGroundAt whether the block at a Y is solid ground
     *                      (collision-solid; plants, fluids, decorations fail)
     * @return beacon Y with solid ground above, at and below it, or
     *         {@code minHeight} when the column has no solid ground
     */
    public static int burialY(int markerY, int minHeight, int maxExclusive, IntPredicate solidGroundAt) {
        int y = Math.clamp(markerY, minHeight, maxExclusive - 1);
        while (y - 2 >= minHeight) {
            if (solidGroundAt.test(y) && solidGroundAt.test(y - 1) && solidGroundAt.test(y - 2)) {
                return y - 1;
            }
            y--;
        }
        return minHeight;
    }
}
