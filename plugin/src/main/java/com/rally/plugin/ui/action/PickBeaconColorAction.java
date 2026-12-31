package com.rally.plugin.ui.action;

import com.rally.core.RallyConstants;
import com.rally.core.model.BeaconColor;
import com.rally.plugin.runtime.Messages;
import com.rally.plugin.runtime.RaceManager;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.Optional;
import org.bukkit.persistence.PersistentDataType;

/** Applies a picked beacon beam color to the edited race. */
@Singleton
public final class PickBeaconColorAction implements EditorAction {

    private final RaceManager races;
    private final Messages messages;

    @Inject
    public PickBeaconColorAction(RaceManager races, Messages messages) {
        this.races = races;
        this.messages = messages;
    }

    @Override
    public void execute(EditorActionContext context) {
        String colorRaw =
                Optional.ofNullable(context.clicked().getItemMeta())
                        .map(meta ->
                                meta.getPersistentDataContainer()
                                        .get(
                                                RallyConstants.key(
                                                        RallyConstants.BEACON_COLOR_PDC_KEY),
                                                PersistentDataType.STRING))
                        .orElse(null);
        if (colorRaw == null) {
            return;
        }
        BeaconColor color;
        try {
            color = BeaconColor.valueOf(colorRaw);
        } catch (IllegalArgumentException e) {
            return;
        }
        races.get(context.raceId())
                .ifPresent(race -> {
                    race.setBeaconColor(color);
                    races.save(race);
                    var loc = messages.forPlayer(context.player());
                    context.player()
                            .sendMessage(
                                    loc.format(
                                            "beacon_color_set",
                                            "{race}",
                                            race.name(),
                                            "{color}",
                                            loc.text(
                                                    "beacon_color_"
                                                            + color.name()
                                                                    .toLowerCase(
                                                                            java.util.Locale
                                                                                    .ROOT))));
                });
    }
}
