package com.rally.plugin.ui.action;

import com.rally.core.RallyConstants;
import com.rally.plugin.runtime.Messages;
import com.rally.plugin.runtime.RaceManager;
import com.rally.plugin.ui.RaceUiService;
import com.rally.plugin.ui.render.VehicleTypesRenderer;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.Optional;
import org.bukkit.persistence.PersistentDataType;

/** Applies a picked vehicle type to the race (adds it to the allowed list). */
@Singleton
public final class PickVehicleTypeAction implements EditorAction {

    private final RaceManager races;
    private final Messages messages;
    private final RaceUiService ui;

    @Inject
    public PickVehicleTypeAction(RaceManager races, Messages messages, RaceUiService ui) {
        this.races = races;
        this.messages = messages;
        this.ui = ui;
    }

    @Override
    public void execute(EditorActionContext context) {
        Optional<String> type = vehicleType(context);
        if (type.isEmpty()) {
            return;
        }
        races.get(context.raceId())
                .ifPresent(race -> {
                    boolean added = race.addVehicle(type.get());
                    races.save(race);
                    var loc = messages.forPlayer(context.player());
                    context.player()
                            .sendMessage(
                                    loc.format(
                                            added ? "vehicle_added" : "vehicle_exists",
                                            "{type}",
                                            type.get(),
                                            "{race}",
                                            race.name()));
                    ui.open(
                            context.player(),
                            VehicleTypesRenderer.INVENTORY_ID,
                            race.id(),
                            context.holder().page());
                });
    }

    private Optional<String> vehicleType(EditorActionContext context) {
        return Optional.ofNullable(context.clicked().getItemMeta())
                .map(meta ->
                        meta.getPersistentDataContainer()
                                .get(
                                        RallyConstants.key(RallyConstants.VEHICLE_TYPE_PDC_KEY),
                                        PersistentDataType.STRING));
    }
}
