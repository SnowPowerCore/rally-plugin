package com.rally.plugin.listener;

import com.rally.core.model.RaceDefinition;
import com.rally.core.model.RaceStage;
import com.rally.plugin.runtime.Messages;
import com.rally.plugin.runtime.RaceManager;
import com.rally.plugin.runtime.place.CrossingIndex;
import com.rally.plugin.runtime.place.MarkerCodec;
import com.rally.plugin.runtime.run.RaceRunService;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.vehicle.VehicleMoveEvent;

/**
 * Hot-path crossing detection for racers on foot or riding anything (boats, pigs with carrot
 * sticks, horses, striders, ...).
 *
 * <p>Marker blocks are solid: the racer stands on top of them, so the feet block coordinates never
 * equal the marker coordinates. Like omega-racing's {@code isKindUnder}, the block at the feet and
 * the block below the feet are both probed (two O(1) hash lookups, no world access).
 *
 * <p>Guards in order of cost: 1. empty crossing index (no configured races) — single boolean check
 * 2. block-change comparison on raw coordinates — no object allocation 3. packed-position hash
 * lookup for the feet block, then the block below Only then are stage and racer membership
 * consulted.
 */
@Singleton
public final class RaceCrossingListener implements Listener {

    private final CrossingIndex crossingIndex;
    private final RaceRunService runs;
    private final RaceManager races;
    private final Messages messages;

    @Inject
    public RaceCrossingListener(
            CrossingIndex crossingIndex,
            RaceRunService runs,
            RaceManager races,
            Messages messages) {
        this.crossingIndex = crossingIndex;
        this.runs = runs;
        this.races = races;
        this.messages = messages;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        handle(
                event.getPlayer().getUniqueId(),
                event.getPlayer().getName(),
                event.getFrom(),
                event.getTo(),
                true);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onVehicleMove(VehicleMoveEvent event) {
        Entity vehicle = event.getVehicle();
        for (Entity passenger : vehicle.getPassengers()) {
            if (passenger instanceof Player player) {
                handle(
                        player.getUniqueId(),
                        player.getName(),
                        event.getFrom(),
                        event.getTo(),
                        false);
            }
        }
    }

    /** Dismounting mid-run cancels the run when the race requires staying mounted. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDismount(EntityDismountEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        for (RaceDefinition race : races.all().values()) {
            if (runs.activeRun(race.id(), player.getUniqueId()) != null
                    && race.isCancelOnDismount()) {
                runs.cancelRun(race.id(), player.getUniqueId());
                player.sendMessage(
                        messages.forPlayer(player)
                                .format("run_cancelled_dismount", "{race}", race.name()));
            }
        }
    }

    private void handle(
            java.util.UUID racerId, String racerName, Location from, Location to, boolean onFoot) {
        if (crossingIndex.isEmpty() || to == null) {
            return;
        }
        if (from.getBlockX() == to.getBlockX()
                && from.getBlockY() == to.getBlockY()
                && from.getBlockZ() == to.getBlockZ()
                && from.getWorld() == to.getWorld()) {
            return;
        }

        String world = to.getWorld().getName();
        int x = to.getBlockX();
        int y = to.getBlockY();
        int z = to.getBlockZ();

        var marker =
                crossingIndex.at(world, x, y, z).or(() -> crossingIndex.at(world, x, y - 1, z));
        if (marker.isEmpty()) {
            marker = captureAreaMarker(world, x, y, z, racerId);
        }
        if (marker.isEmpty()) {
            return;
        }

        RaceDefinition race = races.get(marker.get().raceId()).orElse(null);
        if (race == null || race.stage() != RaceStage.RUNNING) {
            return;
        }
        if (!race.isRacer(racerId)) {
            return;
        }
        boolean mountAllowed =
                onFoot ? race.isFootAllowed() : race.allowsVehicle(vehicleTypeOf(racerId));
        if (!mountAllowed) {
            return;
        }
        runs.onCrossing(racerId, racerName, marker.get(), System.currentTimeMillis());
    }

    /**
     * Capture area: when the exact feet/below lookup misses, markers in the same world column
     * within the race's vertical tolerance still count.
     */
    private java.util.Optional<MarkerCodec.MarkerDescriptor> captureAreaMarker(
            String world, int x, int y, int z, java.util.UUID racerId) {
        java.util.List<CrossingIndex.ColumnEntry> entries = crossingIndex.column(world, x, z);
        if (entries.isEmpty()) {
            return java.util.Optional.empty();
        }
        for (CrossingIndex.ColumnEntry entry : entries) {
            RaceDefinition race = races.get(entry.marker().raceId()).orElse(null);
            if (race != null
                    && race.captureAreaY() > 0
                    && Math.abs(entry.y() - y) <= race.captureAreaY()) {
                return java.util.Optional.of(entry.marker());
            }
        }
        return java.util.Optional.empty();
    }

    private org.bukkit.entity.EntityType vehicleTypeOf(java.util.UUID playerId) {
        Player player = org.bukkit.Bukkit.getPlayer(playerId);
        if (player == null || !player.isInsideVehicle()) {
            return null;
        }
        Entity vehicle = player.getVehicle();
        return vehicle == null ? null : vehicle.getType();
    }
}
