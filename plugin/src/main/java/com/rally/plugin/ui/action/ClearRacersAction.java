package com.rally.plugin.ui.action;

import com.rally.plugin.runtime.Messages;
import com.rally.plugin.runtime.RaceManager;
import com.rally.plugin.ui.RaceUiService;
import com.rally.plugin.ui.render.SetupRenderer;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/** Removes every racer from the race and returns to setup. */
@Singleton
public final class ClearRacersAction implements EditorAction {

    private final RaceManager races;
    private final RaceUiService ui;
    private final Messages messages;

    @Inject
    public ClearRacersAction(RaceManager races, RaceUiService ui, Messages messages) {
        this.races = races;
        this.ui = ui;
        this.messages = messages;
    }

    @Override
    public void execute(EditorActionContext context) {
        races.get(context.raceId())
                .ifPresent(race -> {
                    int removed = race.racers().size();
                    race.clearRacers();
                    races.save(race);
                    context.player()
                            .sendMessage(
                                    messages.forPlayer(context.player())
                                            .format(
                                                    "racers_cleared",
                                                    "{count}",
                                                    String.valueOf(removed),
                                                    "{race}",
                                                    race.name()));
                    ui.open(context.player(), SetupRenderer.INVENTORY_ID, race.id(), 0);
                });
    }
}
