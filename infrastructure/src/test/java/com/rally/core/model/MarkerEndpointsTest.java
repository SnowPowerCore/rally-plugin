package com.rally.core.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class MarkerEndpointsTest {

    private static BlockRef block(int x, int y, int z) {
        return new BlockRef("world", x, y, z);
    }

    private MarkerLine line(BlockRef... blocks) {
        return new MarkerLine(MarkerKind.CHECKPOINT, 0, java.util.List.of(blocks));
    }

    @Test
    void emptyLineHasNoEndpoints() {
        assertThat(MarkerEndpoints.of(new MarkerLine(MarkerKind.START, 0, java.util.List.of())))
                .isEmpty();
    }

    @Test
    void singleBlockLineYieldsOnlyThatBlock() {
        assertThat(MarkerEndpoints.of(line(block(5, 64, 5)))).containsExactly(block(5, 64, 5));
    }

    @Test
    void straightXLinePicksMinAndMaxX() {
        MarkerLine line =
                line(block(3, 64, 10), block(7, 64, 10), block(5, 64, 10), block(1, 64, 10));

        assertThat(MarkerEndpoints.of(line)).containsExactly(block(1, 64, 10), block(7, 64, 10));
    }

    @Test
    void straightZLinePicksMinAndMaxZ() {
        MarkerLine line = line(block(10, 64, 3), block(10, 64, 7), block(10, 64, 5));

        assertThat(MarkerEndpoints.of(line)).containsExactly(block(10, 64, 3), block(10, 64, 7));
    }

    @Test
    void verticalStackCollapsesToOneEndpoint() {
        // Shared coordinates everywhere: the tie rule picks the centroid-nearest
        // block; any choice yields the same beam Y because the Y scan runs upward.
        MarkerLine line = line(block(4, 60, 4), block(4, 64, 4), block(4, 68, 4));

        assertThat(MarkerEndpoints.of(line)).containsExactly(block(4, 64, 4));
    }

    @Test
    void diagonalLineWithEqualSpansUsesXAxis() {
        MarkerLine line = line(block(0, 64, 0), block(1, 64, 1), block(2, 64, 2));

        assertThat(MarkerEndpoints.of(line)).containsExactly(block(0, 64, 0), block(2, 64, 2));
    }

    @Test
    void lShapedLineBreaksSharedCoordinateTiesByCentroidDistance() {
        // spanX == spanZ == 2 → X axis; maxX is shared by three blocks and the
        // centroid-nearest one must win deterministically.
        MarkerLine line =
                line(
                        block(0, 64, 0),
                        block(1, 64, 0),
                        block(2, 64, 0),
                        block(2, 64, 1),
                        block(2, 64, 2));

        assertThat(MarkerEndpoints.of(line)).containsExactly(block(0, 64, 0), block(2, 64, 1));
    }
}
