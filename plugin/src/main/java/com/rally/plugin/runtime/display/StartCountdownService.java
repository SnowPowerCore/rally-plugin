package com.rally.plugin.runtime.display;

import com.rally.core.model.RaceDefinition;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.vehicle.VehicleMoveEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Functional 10-second start countdown shown as big screen-center titles.
 * While it runs, the race's registered racers cannot move (camera rotation
 * is still fine): position changes are reverted, and vehicles carrying a
 * frozen racer are teleported back. Dismounting is blocked so a frozen
 * mounted racer cannot slip the freeze. Everything releases on "GO".
 */
@Singleton
public final class StartCountdownService implements Listener {

    private final JavaPlugin plugin;
    /** Racer ids frozen per race id during its countdown. */
    private final Map<String, Set<UUID>> frozenByRace = new ConcurrentHashMap<>();
    /** Reverse lookup for fast event guards. */
    private final Set<UUID> frozenRacers = ConcurrentHashMap.newKeySet();

    @Inject
    public StartCountdownService(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void startCountdown(RaceDefinition race) {
        Set<UUID> frozen = ConcurrentHashMap.newKeySet();
        for (var racer : race.racers()) {
            frozen.add(racer.playerId());
        }
        frozenByRace.put(race.id(), frozen);
        frozenRacers.addAll(frozen);

        var taskRef = new Object() {
            BukkitTask task;
        };
        taskRef.task = Bukkit.getScheduler().runTaskTimer(plugin, new Runnable() {
            int secondsLeft = 10;

            @Override
            public void run() {
                if (secondsLeft <= 0) {
                    broadcastTitle(Component.text("GO!"),
                        Component.text(race.name() + " has started!",
                            net.kyori.adventure.text.format.NamedTextColor.GREEN));
                    release(race.id());
                    taskRef.task.cancel();
                    return;
                }
                broadcastTitle(Component.text(String.valueOf(secondsLeft)),
                    Component.text("Get ready for " + race.name() + "!"));
                secondsLeft--;
            }
        }, 0L, 20L);
    }

    /** Compensation: release the race's racers without waiting for "GO". */
    public void cancelCountdown(String raceId) {
        release(raceId);
    }

    private void release(String raceId) {
        Set<UUID> frozen = frozenByRace.remove(raceId);
        if (frozen != null) {
            frozenRacers.removeAll(frozen);
        }
    }

    /** Movement freeze: revert any position change, keep camera rotation. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (frozenRacers.isEmpty() || !frozenRacers.contains(event.getPlayer().getUniqueId())) {
            return;
        }
        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null
            || (from.getX() == to.getX() && from.getY() == to.getY() && from.getZ() == to.getZ())) {
            return;
        }
        event.setCancelled(true);
    }

    /** Freeze vehicles carrying a frozen racer by teleporting them back. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onVehicleMove(VehicleMoveEvent event) {
        if (frozenRacers.isEmpty()) {
            return;
        }
        boolean carriesFrozen = event.getVehicle().getPassengers().stream()
            .anyMatch(p -> p instanceof Player player && frozenRacers.contains(player.getUniqueId()));
        if (!carriesFrozen) {
            return;
        }
        event.getVehicle().teleport(event.getFrom());
    }

    /** A frozen mounted racer cannot slip the freeze by dismounting. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDismount(EntityDismountEvent event) {
        if (frozenRacers.contains(event.getEntity().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID playerId = event.getPlayer().getUniqueId();
        if (!frozenRacers.remove(playerId)) {
            return;
        }
        frozenByRace.values().forEach(frozen -> frozen.remove(playerId));
    }

    private void broadcastTitle(Component main, Component subtitle) {
        Title title = Title.title(main, subtitle,
            Title.Times.times(Duration.ofMillis(100), Duration.ofMillis(900), Duration.ofMillis(200)));
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.showTitle(title);
        }
    }
}
