package com.rally.plugin.ui.action;

import com.rally.core.RallyConstants;
import com.rally.plugin.runtime.Messages;
import com.rally.plugin.runtime.RaceManager;
import com.rally.plugin.ui.RaceUiService;
import com.rally.plugin.ui.render.VehiclesRenderer;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.Optional;
import org.bukkit.persistence.PersistentDataType;

/** Removes a vehicle type from the race's allowed list. */
@Singleton
public final class RemoveVehicleAction implements EditorAction {

    private final RaceManager races;
    private final Messages messages;
    private final RaceUiService ui;

    @Inject
    public RemoveVehicleAction(RaceManager races, Messages messages, RaceUiService ui) {
        this.races = races;
        this.messages = messages;
        this.ui = ui;
    }

    @Override
    public void execute(EditorActionContext context) {
        Optional<String> type =
                Optional.ofNullable(context.clicked().getItemMeta())
                        .map(meta ->
                                meta.getPersistentDataContainer()
                                        .get(
                                                RallyConstants.key(
                                                        RallyConstants.VEHICLE_TYPE_PDC_KEY),
                                                PersistentDataType.STRING));
        if (type.isEmpty()) {
            return;
        }
        races.get(context.raceId())
                .ifPresent(race -> {
                    boolean removed = race.removeVehicle(type.get());
                    races.save(race);
                    var loc = messages.forPlayer(context.player());
                    context.player()
                            .sendMessage(
                                    loc.format(
                                            removed ? "vehicle_removed" : "vehicle_not_listed",
                                            "{type}",
                                            type.get(),
                                            "{race}",
                                            race.name()));
                    ui.open(
                            context.player(),
                            VehiclesRenderer.INVENTORY_ID,
                            race.id(),
                            context.holder().page());
                });
    }
}
