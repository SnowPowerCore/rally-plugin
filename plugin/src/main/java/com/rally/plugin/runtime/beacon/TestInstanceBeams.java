package com.rally.plugin.runtime.beacon;

import com.rally.core.model.BeaconColor;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.lang.reflect.Constructor;
import java.util.EnumMap;
import java.util.Map;
import java.util.logging.Level;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.TileState;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Client-side beacon beams through vanilla test instance blocks.
 *
 * <p>The client renders a beacon-style beam for every {@code test_instance_block} block entity,
 * from the block straight up to build height and without any occlusion check, colored by the test
 * status inside the block entity data. Both packets are faked per viewer, so the real world is
 * never touched:
 *
 * <ol>
 *   <li>{@code sendBlockChange} swaps the client-side block to {@code
 *       minecraft:test_instance_block} (buried below ground, so the block model itself stays
 *       invisible).
 *   <li>{@code sendBlockUpdate} delivers block entity data with {@code data.status}; the client
 *       creates the block entity from the fake block state and applies the data, which starts the
 *       beam.
 * </ol>
 *
 * Hiding the beam reverts the client block to the real one; the block change makes the client drop
 * the fake block entity and the beam with it.
 *
 * <p>The fake {@link TileState} is built once per color via reflection into {@code
 * CraftBlockStates}, so no real block is ever placed. If server internals ever move, the service
 * degrades to a logged warning instead of breaking races — {@link #available()} lets callers skip
 * lighting.
 */
@Singleton
public final class TestInstanceBeams {

    private static final String BLOCK_ENTITY_ID = "minecraft:test_instance_block";
    private static final String ERROR_MARKER_TEXT = "rally_checkpoint_marker";

    private final JavaPlugin plugin;

    private final Map<BeaconColor, TileState> fakeStates = new EnumMap<>(BeaconColor.class);
    private volatile boolean available = true;
    private boolean failureLogged;

    @Inject
    public TestInstanceBeams(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    /** False when reflection into server internals failed; lighting is skipped. */
    public boolean available() {
        resolve();
        return available;
    }

    /** Sends the fake block + block entity data so the client renders the beam. */
    public void show(Player viewer, Location location, BeaconColor color) {
        TileState state = fakeState(color);
        if (state == null) {
            return;
        }
        viewer.sendBlockChange(location, Material.TEST_INSTANCE_BLOCK.createBlockData());
        viewer.sendBlockUpdate(location, state);
    }

    /** Reverts the client block to its real state; the client drops the fake beam. */
    public void hide(Player viewer, Location location) {
        viewer.sendBlockChange(location, location.getBlock().getBlockData());
    }

    /** Cached immutable fake state per color — only read by {@code getUpdateNBT}. */
    private synchronized TileState fakeState(BeaconColor color) {
        return fakeStates.computeIfAbsent(color, this::buildFakeState);
    }

    private TileState buildFakeState(BeaconColor color) {
        resolve();
        if (!available) {
            return null;
        }
        try {
            Class<?> compoundTag = Class.forName("net.minecraft.nbt.CompoundTag");
            Constructor<?> newCompound = compoundTag.getConstructor();

            Object data = newCompound.newInstance();
            compoundTag
                    .getMethod("putIntArray", String.class, int[].class)
                    .invoke(data, "size", new int[] {0, 0, 0});
            compoundTag
                    .getMethod("putString", String.class, String.class)
                    .invoke(data, "rotation", "none");
            compoundTag
                    .getMethod("putBoolean", String.class, boolean.class)
                    .invoke(data, "ignore_entities", false);
            compoundTag
                    .getMethod("putString", String.class, String.class)
                    .invoke(data, "status", color.statusId());
            if (color.errorMarker()) {
                compoundTag
                        .getMethod("putString", String.class, String.class)
                        .invoke(data, "error_message", ERROR_MARKER_TEXT);
            }

            Object root = newCompound.newInstance();
            compoundTag
                    .getMethod("putString", String.class, String.class)
                    .invoke(root, "id", BLOCK_ENTITY_ID);
            compoundTag
                    .getMethod("put", String.class, Class.forName("net.minecraft.nbt.Tag"))
                    .invoke(root, "data", data);

            Object registryAccess =
                    Class.forName("org.bukkit.craftbukkit.CraftRegistry")
                            .getMethod("getMinecraftRegistry")
                            .invoke(null);
            Object blockPos =
                    Class.forName("net.minecraft.core.BlockPos")
                            .getConstructor(int.class, int.class, int.class)
                            .newInstance(0, 0, 0);
            Object state =
                    Class.forName("org.bukkit.craftbukkit.block.CraftBlockStates")
                            .getMethod(
                                    "getBlockState",
                                    Class.forName("net.minecraft.core.RegistryAccess"),
                                    Class.forName("net.minecraft.core.BlockPos"),
                                    Material.class,
                                    compoundTag)
                            .invoke(
                                    null,
                                    registryAccess,
                                    blockPos,
                                    Material.TEST_INSTANCE_BLOCK,
                                    root);

            if (state instanceof TileState tile) {
                return tile;
            }
            return failure("CraftBlockStates did not return a tile state for " + BLOCK_ENTITY_ID);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return failure(e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    private TileState failure(String message) {
        available = false;
        if (!failureLogged) {
            failureLogged = true;
            plugin.getLogger()
                    .log(
                            Level.SEVERE,
                            "Checkpoint beacon lighting is disabled — server internals do not match: "
                                    + message);
        }
        return null;
    }

    private volatile boolean resolved;

    private void resolve() {
        if (resolved) {
            return;
        }
        synchronized (this) {
            if (!resolved) {
                resolved = true;
                try {
                    Class.forName("org.bukkit.craftbukkit.block.CraftBlockStates");
                    Class.forName("net.minecraft.nbt.CompoundTag");
                } catch (ClassNotFoundException e) {
                    available = false;
                }
            }
        }
    }
}
