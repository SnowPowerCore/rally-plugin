package com.rally.plugin.runtime.pause;

import com.rally.core.model.RaceDefinition;
import com.rally.core.model.RaceRun;
import com.rally.core.model.RaceStage;
import com.rally.plugin.runtime.RaceManager;
import com.rally.plugin.runtime.Settings;
import com.rally.plugin.runtime.run.RaceRunService;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.vehicle.VehicleMoveEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.UUID;

/**
 * Event side of the race pause. Quit events distinguish connection loss
 * ({@code TIMED_OUT}/{@code ERRONEOUS_STATE} — crash, dead internet) from
 * manual play ({@code DISCONNECTED}/{@code KICKED}) and only the former
 * pauses the race. While frozen, racer position changes are pinned by
 * rewriting the event target with the origin coordinates but the target
 * rotation — the camera stays usable. A join of the last missing racer
 * auto-starts the resume countdown after a short load grace period.
 */
@Singleton
public final class RacePauseListener implements Listener {

    private final RaceManager races;
    private final RaceRunService runs;
    private final RacePauseService pauses;
    private final Settings settings;
    private final JavaPlugin plugin;

    @Inject
    public RacePauseListener(RaceManager races,
                             RaceRunService runs,
                             RacePauseService pauses,
                             Settings settings,
                             JavaPlugin plugin) {
        this.races = races;
        this.runs = runs;
        this.pauses = pauses;
        this.settings = settings;
        this.plugin = plugin;
    }

    /** Connection-loss quit of an unfinished racer pauses the race. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        PlayerQuitEvent.QuitReason reason = event.getReason();
        if (reason != PlayerQuitEvent.QuitReason.TIMED_OUT
            && reason != PlayerQuitEvent.QuitReason.ERRONEOUS_STATE) {
            return; // manual disconnect or kick is the racer's own choice
        }
        UUID playerId = event.getPlayer().getUniqueId();
        for (RaceDefinition race : races.all().values()) {
            if (race.stage() != RaceStage.RUNNING || !race.isRacer(playerId)) {
                continue;
            }
            RaceRun run = runs.activeRun(race.id(), playerId);
            if (run != null && run.isFinished()) {
                continue; // already done — nothing to protect
            }
            pauses.pause(race, event.getPlayer().getName());
            return;
        }
    }

    /** Auto-resume once every registered racer is back and loaded. */
    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        UUID playerId = player.getUniqueId();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            for (RaceDefinition race : races.all().values()) {
                if (race.stage() == RaceStage.PAUSED
                    && race.isRacer(playerId)
                    && pauses.allRacersOnline(race)) {
                    pauses.beginResume(race);
                }
            }
        }, settings.pauseAutoResumeDelayTicks());
    }

    /** Frozen racers keep their camera but their position is pinned. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (!pauses.hasFrozenRacers() || !pauses.isFrozen(event.getPlayer().getUniqueId())) {
            return;
        }
        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null
            || (from.getX() == to.getX() && from.getY() == to.getY() && from.getZ() == to.getZ())) {
            return; // pure camera rotation — allowed
        }
        event.setTo(new Location(from.getWorld(), from.getX(), from.getY(), from.getZ(),
            to.getYaw(), to.getPitch()));
    }

    /** Vehicles carrying a frozen racer are teleported back. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onVehicleMove(VehicleMoveEvent event) {
        if (!pauses.hasFrozenRacers()) {
            return;
        }
        for (Entity passenger : event.getVehicle().getPassengers()) {
            if (passenger instanceof Player player && pauses.isFrozen(player.getUniqueId())) {
                event.getVehicle().teleport(event.getFrom());
                return;
            }
        }
    }
}
