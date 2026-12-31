package com.rally.plugin.runtime.beacon;

import com.rally.core.model.BeaconColor;
import com.rally.core.model.BeamPlacement;
import com.rally.core.model.BlockRef;
import com.rally.core.model.MarkerEndpoints;
import com.rally.core.model.MarkerKind;
import com.rally.core.model.MarkerLine;
import com.rally.core.model.RaceDefinition;
import com.rally.core.model.RaceStage;
import com.rally.plugin.runtime.RaceManager;
import com.rally.plugin.runtime.Settings;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

/**
 * Owns which single marker is lit for each racer of each rally race.
 *
 * <p>Invariant (enforced at this layer, not by callers): {@link #litByRace} is the only mutable
 * state and maps {@code raceId -> racerId -> exactly one {@link LitTarget}}. Every mutation goes
 * through the synchronized {@link #switchTarget}/{@link #clear}/{@link #clearRace}/{@link
 * #clearAll} methods, which hide the previous beam and show the next one in one step on the main
 * thread — a racer can therefore never have two lit markers, and the switch is atomic for the
 * viewer.
 *
 * <p>Beams are only rendered for the racer itself (not spectators), survive disconnects (keyed by
 * UUID, re-asserted on join) and are re-sent at a low configured rate so chunk reloads cannot
 * permanently swallow them.
 */
@Singleton
public final class CheckpointBeaconService {

    public record BeamPosition(String world, int x, int y, int z) {}

    /** The marker a racer has to reach next, with its precomputed beam columns. */
    public record LitTarget(MarkerKind kind, int index, List<BeamPosition> beams) {}

    private final RaceManager races;
    private final TestInstanceBeams beams;
    private final Settings settings;
    private final JavaPlugin plugin;

    /** The one lit target per racer per race — the authoritative state. */
    private final Map<String, Map<UUID, LitTarget>> litByRace = new LinkedHashMap<>();

    /** Precomputed beam columns per marker line; invalidated on race changes. */
    private final Map<String, Map<String, List<BeamPosition>>> beamCache = new LinkedHashMap<>();

    private BukkitTask assertTask;

    @Inject
    public CheckpointBeaconService(
            RaceManager races, TestInstanceBeams beams, Settings settings, JavaPlugin plugin) {
        this.races = races;
        this.beams = beams;
        this.settings = settings;
        this.plugin = plugin;
    }

    /** Racer crossed the start line: light the first checkpoint or the finish. */
    public void onRunStarted(RaceDefinition race, UUID racerId) {
        switchTarget(race, racerId, targetAfter(race, 0));
    }

    /** Racer crossed checkpoint ordinal {@code passedOrdinal}: light the next target. */
    public void onCheckpointPassed(RaceDefinition race, UUID racerId, int passedOrdinal) {
        switchTarget(race, racerId, targetAfter(race, passedOrdinal + 1));
    }

    /** Racer finished (or the run ended otherwise): remove their light. */
    public void onRunFinished(RaceDefinition race, UUID racerId) {
        clear(race.id(), racerId);
    }

    /**
     * Re-lights the correct target for a run restored from persisted state (restart compensation
     * keeps runs, but the in-memory lights are gone).
     */
    public void resumeLighting(RaceDefinition race, UUID racerId, int checkpointsPassed) {
        switchTarget(race, racerId, targetAfter(race, checkpointsPassed));
    }

    public void start() {
        stop();
        int period = settings.beaconRefreshPeriodTicks();
        assertTask =
                Bukkit.getScheduler().runTaskTimer(plugin, this::assertVisible, period, period);
    }

    public void stop() {
        if (assertTask != null) {
            assertTask.cancel();
            assertTask = null;
        }
    }

    /**
     * Re-sends the fake packets for every lit target. Chunk reloads (leaving and re-entering the
     * area, reconnects) silently discard client-side block entities, so a low-rate re-assert keeps
     * beams visible without tracking client chunk state. Two packets per racer — negligible.
     */
    private void assertVisible() {
        if (!beams.available() || litByRace.isEmpty()) {
            return;
        }
        for (Map.Entry<String, Map<UUID, LitTarget>> raceEntry : litByRace.entrySet()) {
            RaceDefinition race = races.get(raceEntry.getKey()).orElse(null);
            if (race == null || race.stage() != RaceStage.RUNNING) {
                continue;
            }
            BeaconColor color = race.beaconColor();
            for (Map.Entry<UUID, LitTarget> entry : raceEntry.getValue().entrySet()) {
                LitTarget target = entry.getValue();
                Player viewer = Bukkit.getPlayer(entry.getKey());
                if (target == null || viewer == null) {
                    continue;
                }
                if (color == BeaconColor.OFF) {
                    hide(viewer, target); // lights off — revert any stale client beams
                } else {
                    show(viewer, target, color);
                }
            }
        }
    }

    /**
     * Single atomic mutation point. {@code next == null} clears the light. The map write and the
     * hide/show packet pair happen under the same lock on the main thread, so the visible state
     * never shows two markers.
     */
    private synchronized void switchTarget(RaceDefinition race, UUID racerId, LitTarget next) {
        if (next == null) {
            clear(race.id(), racerId);
            return;
        }
        Map<UUID, LitTarget> byRacer =
                litByRace.computeIfAbsent(race.id(), k -> new LinkedHashMap<>());
        LitTarget previous = byRacer.put(racerId, next);
        if (previous != null && previous.equals(next)) {
            byRacer.put(racerId, previous);
            return;
        }
        Player viewer = Bukkit.getPlayer(racerId);
        if (viewer == null) {
            return; // re-assert loop lights it once they are back online
        }
        if (previous != null) {
            hide(viewer, previous);
        }
        show(viewer, next, race.beaconColor());
    }

    /** Removes one racer's light; synchronized like every other mutation. */
    public synchronized void clear(String raceId, UUID racerId) {
        Map<UUID, LitTarget> byRacer = litByRace.get(raceId);
        if (byRacer == null) {
            return;
        }
        LitTarget previous = byRacer.remove(racerId);
        Player viewer = Bukkit.getPlayer(racerId);
        if (previous != null && viewer != null) {
            hide(viewer, previous);
        }
        if (byRacer.isEmpty()) {
            litByRace.remove(raceId);
        }
    }

    /** Removes every light of one race (stage stop, reset, race deletion). */
    public synchronized void clearRace(String raceId) {
        Map<UUID, LitTarget> byRacer = litByRace.remove(raceId);
        beamCache.remove(raceId);
        if (byRacer == null) {
            return;
        }
        for (Map.Entry<UUID, LitTarget> entry : byRacer.entrySet()) {
            Player viewer = Bukkit.getPlayer(entry.getKey());
            if (viewer != null) {
                hide(viewer, entry.getValue());
            }
        }
    }

    /** Disable-time cleanup: revert every fake block for every online viewer. */
    public synchronized void clearAll() {
        for (Map.Entry<String, Map<UUID, LitTarget>> raceEntry : litByRace.entrySet()) {
            for (Map.Entry<UUID, LitTarget> entry : raceEntry.getValue().entrySet()) {
                Player viewer = Bukkit.getPlayer(entry.getKey());
                if (viewer != null) {
                    hide(viewer, entry.getValue());
                }
            }
        }
        litByRace.clear();
        beamCache.clear();
    }

    /**
     * Race definitions changed (save, marker edit, delete): recompute beam columns lazily and
     * remove lights of races that no longer exist.
     */
    public synchronized void racesChanged(Map<String, RaceDefinition> all) {
        beamCache.clear();
        for (String raceId : List.copyOf(litByRace.keySet())) {
            if (!all.containsKey(raceId)) {
                clearRace(raceId);
            }
        }
    }

    /** Next target after {@code checkpointOrdinal} checkpoints were passed. */
    private LitTarget targetAfter(RaceDefinition race, int checkpointOrdinal) {
        List<MarkerLine> checkpoints = race.activeCheckpointLines();
        if (checkpointOrdinal < checkpoints.size()) {
            MarkerLine line = checkpoints.get(checkpointOrdinal);
            return new LitTarget(MarkerKind.CHECKPOINT, line.index(), beamPositions(race, line));
        }
        MarkerLine finish = race.finishLine().orElse(null);
        if (finish == null || finish.isEmpty()) {
            return null;
        }
        return new LitTarget(MarkerKind.FINISH, 0, beamPositions(race, finish));
    }

    private List<BeamPosition> beamPositions(RaceDefinition race, MarkerLine line) {
        String cacheKey = line.kind().name() + ":" + line.index();
        return beamCache
                .computeIfAbsent(race.id(), k -> new LinkedHashMap<>())
                .computeIfAbsent(cacheKey, k -> computeBeamPositions(line));
    }

    /** Beam columns at the line's left/right endpoints, one Y scan per endpoint. */
    private List<BeamPosition> computeBeamPositions(MarkerLine line) {
        List<BeamPosition> positions = new ArrayList<>(2);
        for (BlockRef endpoint : MarkerEndpoints.of(line)) {
            World world = Bukkit.getWorld(endpoint.world());
            if (world == null) {
                continue;
            }
            positions.add(
                    new BeamPosition(
                            endpoint.world(), endpoint.x(), beamY(world, endpoint), endpoint.z()));
        }
        return positions;
    }

    /**
     * Y of the fake beacon block in a column via {@link BeamPlacement}: one block below the true
     * ground of the column (anything without collision is skipped scanning down from the marker —
     * air, fluids, plants, snow layers, decorations), with thin ground skipped so the block always
     * rests on solid ground and can never hang in air or fluid. If a column has no solid ground at
     * all, the beacon settles at the world minimum — the bedrock floor, i.e. below every real
     * ground block.
     */
    private int beamY(World world, BlockRef block) {
        return BeamPlacement.burialY(
                block.y(),
                world.getMinHeight(),
                world.getMaxHeight(),
                y -> world.getBlockAt(block.x(), y, block.z()).isSolid());
    }

    private void show(Player viewer, LitTarget target, BeaconColor color) {
        if (color == BeaconColor.OFF) {
            return; // lights disabled for this race — nothing to render
        }
        for (BeamPosition beam : target.beams()) {
            World world = Bukkit.getWorld(beam.world());
            if (world != null) {
                beams.show(viewer, new Location(world, beam.x(), beam.y(), beam.z()), color);
            }
        }
    }

    private void hide(Player viewer, LitTarget target) {
        for (BeamPosition beam : target.beams()) {
            World world = Bukkit.getWorld(beam.world());
            if (world != null) {
                beams.hide(viewer, new Location(world, beam.x(), beam.y(), beam.z()));
            }
        }
    }
}
