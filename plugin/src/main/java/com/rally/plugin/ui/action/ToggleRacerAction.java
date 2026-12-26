package com.rally.plugin.ui.action;

import com.rally.core.RallyConstants;
import com.rally.core.model.RacerEntry;
import com.rally.plugin.runtime.Messages;
import com.rally.plugin.runtime.RaceManager;
import com.rally.plugin.ui.RaceUiService;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.bukkit.Bukkit;
import org.bukkit.persistence.PersistentDataType;

import java.util.Optional;
import java.util.UUID;

/** Toggles racer membership for the player carried in the clicked head. */
@Singleton
public final class ToggleRacerAction implements EditorAction {

    private final RaceManager races;
    private final RaceUiService ui;
    private final Messages messages;

    @Inject
    public ToggleRacerAction(RaceManager races, RaceUiService ui, Messages messages) {
        this.races = races;
        this.ui = ui;
        this.messages = messages;
    }

    @Override
    public void execute(EditorActionContext context) {
        String uuidRaw = Optional.ofNullable(context.clicked().getItemMeta())
            .map(meta -> meta.getPersistentDataContainer().get(
                RallyConstants.key(RallyConstants.RACER_UUID_PDC_KEY), PersistentDataType.STRING))
            .orElse(null);
        if (uuidRaw == null) {
            return;
        }
        UUID racerId;
        try {
            racerId = UUID.fromString(uuidRaw);
        } catch (IllegalArgumentException e) {
            return;
        }
        var holder = context.holder();
        races.get(context.raceId()).ifPresent(race -> {
            if (race.isRacer(racerId)) {
                race.removeRacer(racerId);
                context.player().sendMessage(messages.format("racer_removed", "{race}", race.name()));
            } else {
                var online = Bukkit.getPlayer(racerId);
                String name = online != null ? online.getName() : "unknown";
                race.addRacer(new RacerEntry(racerId, name));
                context.player().sendMessage(messages.format("racer_added",
                    "{player}", name, "{race}", race.name()));
            }
            races.save(race);
            ui.open(context.player(), holder.layoutId(), race.id(), holder.page(), holder.arg());
        });
    }
}
