package com.rally.plugin.ui.action;

import com.rally.plugin.runtime.Messages;
import com.rally.plugin.runtime.RaceManager;
import com.rally.plugin.ui.RaceUiService;
import com.rally.plugin.ui.render.MiscRenderer;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * Toggles the race's sidebar leaderboard. When clicked inside Race Misc, the inventory is
 * re-rendered so the ingot reflects the new state; the same item in Race Setup (or anywhere else)
 * just toggles in place.
 */
@Singleton
public final class ToggleLeaderboardAction implements EditorAction {

    private final RaceManager races;
    private final RaceUiService ui;
    private final Messages messages;

    @Inject
    public ToggleLeaderboardAction(RaceManager races, RaceUiService ui, Messages messages) {
        this.races = races;
        this.ui = ui;
        this.messages = messages;
    }

    @Override
    public void execute(EditorActionContext context) {
        races.get(context.raceId())
                .ifPresent(race -> {
                    race.setLeaderboardEnabled(!race.isLeaderboardEnabled());
                    races.save(race);
                    context.player()
                            .sendMessage(
                                    messages.forPlayer(context.player())
                                            .format(
                                                    race.isLeaderboardEnabled()
                                                            ? "leaderboard_on"
                                                            : "leaderboard_off",
                                                    "{race}",
                                                    race.name()));
                    if (MiscRenderer.INVENTORY_ID.equals(context.holder().layoutId())) {
                        ui.open(context.player(), context.holder().layoutId(), race.id(), 0);
                    }
                });
    }
}
