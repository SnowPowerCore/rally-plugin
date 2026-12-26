package com.rally.plugin.ui.action;

import com.rally.core.model.RaceDefinition;
import com.rally.core.model.RaceStage;
import com.rally.plugin.runtime.RaceManager;
import com.rally.plugin.runtime.stage.RaceStageService;
import com.rally.plugin.ui.RaceUiService;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/** Stage switch: forwards to the transition matching the current stage. */
@Singleton
public final class StageSwitchAction implements EditorAction {

    private final RaceManager races;
    private final RaceStageService stages;
    private final RaceUiService ui;

    @Inject
    public StageSwitchAction(RaceManager races, RaceStageService stages, RaceUiService ui) {
        this.races = races;
        this.stages = stages;
        this.ui = ui;
    }

    @Override
    public void execute(EditorActionContext context) {
        RaceDefinition race = races.get(context.raceId()).orElse(null);
        if (race == null) {
            return;
        }
        boolean changed = switch (race.stage()) {
            case SETUP -> stages.toReady(context.player(), race.id());
            case READY -> stages.toRunning(context.player(), race.id());
            case RUNNING -> stages.stop(context.player(), race.id());
            case PAUSED -> stages.resumeFromPause(context.player(), race.id());
            case ENDED -> stages.toSetup(context.player(), race.id());
        };
        if (changed && race.stage() != RaceStage.ENDED) {
            ui.open(context.player(), context.holder().layoutId(), race.id(), 0);
        }
    }
}
