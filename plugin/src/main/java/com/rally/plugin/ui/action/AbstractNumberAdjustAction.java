package com.rally.plugin.ui.action;

import com.rally.plugin.runtime.RaceManager;
import com.rally.plugin.ui.RaceUiService;
import com.rally.plugin.ui.render.CaptureAdjustRenderer;
import jakarta.inject.Inject;

/**
 * Base for the ± number-adjust actions: the open layout decides whether checkpoints or the capture
 * area is being edited.
 */
public abstract class AbstractNumberAdjustAction implements EditorAction {

    private final RaceManager races;
    private final RaceUiService ui;

    @Inject
    protected AbstractNumberAdjustAction(RaceManager races, RaceUiService ui) {
        this.races = races;
        this.ui = ui;
    }

    protected abstract int delta();

    @Override
    public void execute(EditorActionContext context) {
        var holder = context.holder();
        boolean capture = CaptureAdjustRenderer.INVENTORY_ID.equals(holder.layoutId());
        races.get(context.raceId())
                .ifPresent(race -> {
                    if (capture) {
                        race.setCaptureAreaY(clamp(race.captureAreaY() + delta()));
                    } else {
                        race.setCheckpointCount(clamp(race.checkpointCount() + delta()));
                    }
                    races.save(race);
                    ui.open(context.player(), holder.layoutId(), race.id(), 0);
                });
    }

    private static int clamp(int value) {
        return Math.max(0, Math.min(32, value));
    }
}
