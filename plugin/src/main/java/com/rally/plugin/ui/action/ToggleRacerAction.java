package com.rally.plugin.ui.action;

import com.rally.core.RallyConstants;
import com.rally.core.model.RacerEntry;
import com.rally.plugin.runtime.Messages;
import com.rally.plugin.runtime.RaceManager;
import com.rally.plugin.runtime.display.RaceScoreboardService;
import com.rally.plugin.runtime.run.RaceRunService;
import com.rally.plugin.ui.RaceUiService;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

/** Toggles racer membership for the player carried in the clicked head. */
@Singleton
public final class ToggleRacerAction implements EditorAction {

    private final RaceManager races;
    private final RaceUiService ui;
    private final Messages messages;
    private final RaceRunService runs;
    private final RaceScoreboardService scoreboards;

    @Inject
    public ToggleRacerAction(
            RaceManager races,
            RaceUiService ui,
            Messages messages,
            RaceRunService runs,
            RaceScoreboardService scoreboards) {
        this.races = races;
        this.ui = ui;
        this.messages = messages;
        this.runs = runs;
        this.scoreboards = scoreboards;
    }

    @Override
    public void execute(EditorActionContext context) {
        String uuidRaw =
                Optional.ofNullable(context.clicked().getItemMeta())
                        .map(meta ->
                                meta.getPersistentDataContainer()
                                        .get(
                                                RallyConstants.key(
                                                        RallyConstants.RACER_UUID_PDC_KEY),
                                                PersistentDataType.STRING))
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
        races.get(context.raceId())
                .ifPresent(race -> {
                    if (race.isRacer(racerId)) {
                        race.removeRacer(racerId);
                        // A removed player is no longer a participant: drop their run
                        // (also clears the lit beacon) and their sidebar immediately.
                        runs.cancelRun(race.id(), racerId);
                        Player removed = Bukkit.getPlayer(racerId);
                        if (removed != null) {
                            scoreboards.clear(removed);
                        }
                        var loc = messages.forPlayer(context.player());
                        context.player()
                                .sendMessage(loc.format("racer_removed", "{race}", race.name()));
                    } else {
                        var online = Bukkit.getPlayer(racerId);
                        String name = online != null ? online.getName() : "unknown";
                        race.addRacer(new RacerEntry(racerId, name));
                        context.player()
                                .sendMessage(
                                        messages.forPlayer(context.player())
                                                .format(
                                                        "racer_added",
                                                        "{player}",
                                                        name,
                                                        "{race}",
                                                        race.name()));
                    }
                    races.save(race);
                    ui.open(
                            context.player(),
                            holder.layoutId(),
                            race.id(),
                            holder.page(),
                            holder.arg());
                });
    }
}
