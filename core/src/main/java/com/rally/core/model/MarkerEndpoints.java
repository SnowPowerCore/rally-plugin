package com.rally.core.model;

import java.util.List;

/**
 * Left-most and right-most blocks of a marker line: the two endpoints along the line's dominant
 * horizontal axis. Ties on a shared endpoint coordinate resolve to the block closest to the line
 * centroid, keeping the selection deterministic for irregular lines. A single-block line yields
 * that block only. Pure primitives, no Bukkit types — unit-testable.
 */
public final class MarkerEndpoints {

    private MarkerEndpoints() {}

    public static List<BlockRef> of(MarkerLine line) {
        List<BlockRef> blocks = line.blocks();
        if (blocks.size() <= 1) {
            return blocks.isEmpty() ? List.of() : List.of(blocks.getFirst());
        }

        int minX = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxZ = Integer.MIN_VALUE;
        long sumX = 0;
        long sumY = 0;
        long sumZ = 0;
        for (BlockRef block : blocks) {
            minX = Math.min(minX, block.x());
            maxX = Math.max(maxX, block.x());
            minZ = Math.min(minZ, block.z());
            maxZ = Math.max(maxZ, block.z());
            sumX += block.x();
            sumY += block.y();
            sumZ += block.z();
        }

        // Diagonal-ish lines pick the axis with the wider span; equal spans use X.
        boolean xAxis = (long) maxX - minX >= (long) maxZ - minZ;
        double centroidX = (double) sumX / blocks.size();
        double centroidY = (double) sumY / blocks.size();
        double centroidZ = (double) sumZ / blocks.size();

        BlockRef from = select(blocks, xAxis, true, centroidX, centroidY, centroidZ);
        BlockRef to = select(blocks, xAxis, false, centroidX, centroidY, centroidZ);
        return from.equals(to) ? List.of(from) : List.of(from, to);
    }

    /** Endpoint block on the given axis side; ties resolve to the centroid-nearest block. */
    private static BlockRef select(
            List<BlockRef> blocks,
            boolean xAxis,
            boolean lowest,
            double centroidX,
            double centroidY,
            double centroidZ) {
        BlockRef best = null;
        long bestAxis = 0;
        double bestDistance = 0;
        for (BlockRef block : blocks) {
            long axis = xAxis ? block.x() : block.z();
            if (best == null) {
                best = block;
                bestAxis = axis;
                bestDistance = distance(block, centroidX, centroidY, centroidZ);
                continue;
            }
            boolean closer = lowest ? axis < bestAxis : axis > bestAxis;
            boolean tied = axis == bestAxis;
            if (closer
                    || (tied && distance(block, centroidX, centroidY, centroidZ) < bestDistance)) {
                best = block;
                bestAxis = axis;
                bestDistance = distance(block, centroidX, centroidY, centroidZ);
            }
        }
        return best;
    }

    private static double distance(BlockRef block, double x, double y, double z) {
        double dx = block.x() - x;
        double dy = block.y() - y;
        double dz = block.z() - z;
        return dx * dx + dy * dy + dz * dz;
    }
}
