package com.rally.core.model;

import java.util.Objects;

/**
 * A position marker in the world, stored with plain primitives so it can be serialized directly and
 * compared cheaply without Bukkit Location allocation.
 */
public record BlockRef(String world, int x, int y, int z) {

    public BlockRef {
        Objects.requireNonNull(world, "world");
    }

    @Override
    public String toString() {
        return world + "," + x + "," + y + "," + z;
    }
}
