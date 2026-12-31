package com.rally.plugin.ui.action;

import com.rally.plugin.ui.RaceUiService;
import jakarta.inject.Inject;

/** Base for pagination actions: same inventory, adjacent page, arg preserved. */
public abstract class AbstractPageAction implements EditorAction {

    private final RaceUiService ui;

    @Inject
    protected AbstractPageAction(RaceUiService ui) {
        this.ui = ui;
    }

    protected abstract int delta();

    @Override
    public void execute(EditorActionContext context) {
        var holder = context.holder();
        ui.open(
                context.player(),
                holder.layoutId(),
                context.raceId(),
                Math.max(0, holder.page() + delta()),
                holder.arg());
    }
}
