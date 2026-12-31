package com.rally.plugin.ui.action;

import com.rally.plugin.runtime.Messages;
import com.rally.plugin.runtime.RaceManager;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * Toggles whether racers may start a run while another run of the same race is still active.
 * Disallowed runs start only when the race is idle.
 */
@Singleton
public final class ToggleConcurrentAction implements EditorAction {

    private final RaceManager races;
    private final Messages messages;

    @Inject
    public ToggleConcurrentAction(RaceManager races, Messages messages) {
        this.races = races;
        this.messages = messages;
    }

    @Override
    public void execute(EditorActionContext context) {
        races.get(context.raceId())
                .ifPresent(race -> {
                    race.setConcurrentRuns(!race.allowsConcurrentRuns());
                    races.save(race);
                    context.player()
                            .sendMessage(
                                    messages.forPlayer(context.player())
                                            .format(
                                                    race.allowsConcurrentRuns()
                                                            ? "concurrent_state_on"
                                                            : "concurrent_state_off",
                                                    "{race}",
                                                    race.name()));
                });
    }
}
