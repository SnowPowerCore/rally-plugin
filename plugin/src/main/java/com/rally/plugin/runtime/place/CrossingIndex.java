package com.rally.plugin.runtime.place;

import com.rally.core.model.BlockRef;
import com.rally.core.model.MarkerKind;
import com.rally.core.model.RaceDefinition;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Precomputed O(1) lookup from world block coordinates to the marker line they belong to. Rebuilt
 * on demand from race definitions; never touched on the movement hot path except for plain hash
 * lookups.
 */
public final class CrossingIndex {

    /** Bukkit-style packed block position: x<<38 | z<<12 | y. */
    private final Map<String, Map<Long, MarkerCodec.MarkerDescriptor>> byWorld = new HashMap<>();

    /** Column index by packed x<<26|z: all marker descriptors with their Y. */
    private final Map<String, Map<Long, List<ColumnEntry>>> columnsByWorld = new HashMap<>();

    public record ColumnEntry(int y, MarkerCodec.MarkerDescriptor marker) {}

    public void rebuild(Map<String, RaceDefinition> races) {
        byWorld.clear();
        columnsByWorld.clear();
        for (RaceDefinition race : races.values()) {
            if (!race.hasStartAndFinish()) {
                continue;
            }
            for (var line : race.markers()) {
                for (BlockRef block : line.blocks()) {
                    MarkerKind kind = line.kind();
                    MarkerCodec.MarkerDescriptor descriptor =
                            new MarkerCodec.MarkerDescriptor(race.id(), kind, line.index());
                    byWorld.computeIfAbsent(block.world(), w -> new HashMap<>())
                            .put(pack(block.x(), block.y(), block.z()), descriptor);
                    columnsByWorld
                            .computeIfAbsent(block.world(), w -> new HashMap<>())
                            .computeIfAbsent(
                                    packColumn(block.x(), block.z()), c -> new ArrayList<>())
                            .add(new ColumnEntry(block.y(), descriptor));
                }
            }
        }
    }

    public Optional<MarkerCodec.MarkerDescriptor> at(String world, int x, int y, int z) {
        Map<Long, MarkerCodec.MarkerDescriptor> worldMap = byWorld.get(world);
        if (worldMap == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(worldMap.get(pack(x, y, z)));
    }

    /** All markers in the world column at (x, z), for capture-area checks. */
    public List<ColumnEntry> column(String world, int x, int z) {
        Map<Long, List<ColumnEntry>> worldMap = columnsByWorld.get(world);
        if (worldMap == null) {
            return List.of();
        }
        List<ColumnEntry> entries = worldMap.get(packColumn(x, z));
        return entries == null ? List.of() : entries;
    }

    public boolean isEmpty() {
        return byWorld.isEmpty();
    }

    public static long pack(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFF);
    }

    public static long packColumn(int x, int z) {
        return ((long) (x & 0x3FFFFFF) << 26) | (z & 0x3FFFFFF);
    }
}
