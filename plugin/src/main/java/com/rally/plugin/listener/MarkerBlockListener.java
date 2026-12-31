package com.rally.plugin.listener;

import com.rally.core.model.RaceDefinition;
import com.rally.plugin.runtime.Messages;
import com.rally.plugin.runtime.RaceManager;
import com.rally.plugin.runtime.place.MarkerCodec;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;

/**
 * Placing a stamped marker item tags the block (chunk PDC) and registers it in the race definition;
 * breaking a tagged block requires admin permission and removes the marker everywhere.
 */
@Singleton
public final class MarkerBlockListener implements Listener {

    private final RaceManager races;
    private final Messages messages;

    @Inject
    public MarkerBlockListener(RaceManager races, Messages messages) {
        this.races = races;
        this.messages = messages;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        MarkerCodec.MarkerDescriptor descriptor =
                MarkerCodec.fromItem(event.getItemInHand()).orElse(null);
        if (descriptor == null) {
            return;
        }
        RaceDefinition race = races.get(descriptor.raceId()).orElse(null);
        if (race == null) {
            return;
        }

        MarkerCodec.tagBlock(event.getBlockPlaced(), descriptor);
        race.ensureLine(descriptor.kind(), descriptor.index())
                .addBlock(
                        new com.rally.core.model.BlockRef(
                                event.getBlockPlaced().getWorld().getName(),
                                event.getBlockPlaced().getX(),
                                event.getBlockPlaced().getY(),
                                event.getBlockPlaced().getZ()));
        races.save(race);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        MarkerCodec.MarkerDescriptor descriptor =
                MarkerCodec.fromBlock(event.getBlock()).orElse(null);
        if (descriptor == null) {
            return;
        }
        RaceDefinition race = races.get(descriptor.raceId()).orElse(null);
        if (race == null) {
            MarkerCodec.clearBlock(event.getBlock());
            return;
        }

        if (!event.getPlayer().hasPermission("rally.admin")) {
            event.setCancelled(true);
            event.getPlayer()
                    .sendMessage(
                            messages.forPlayer(event.getPlayer())
                                    .format("marker_protected", "{race}", race.name()));
            return;
        }

        race.line(descriptor.kind(), descriptor.index())
                .ifPresent(line ->
                        line.removeBlock(
                                new com.rally.core.model.BlockRef(
                                        event.getBlock().getWorld().getName(),
                                        event.getBlock().getX(),
                                        event.getBlock().getY(),
                                        event.getBlock().getZ())));
        MarkerCodec.clearBlock(event.getBlock());
        races.save(race);
        var loc = messages.forPlayer(event.getPlayer());
        event.getPlayer()
                .sendMessage(
                        loc.format(
                                "marker_removed",
                                "{race}",
                                race.name(),
                                "{kind}",
                                descriptor.kind().name().toLowerCase()));
    }
}
