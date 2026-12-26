package com.rally.plugin.ui.action;

import com.rally.plugin.ui.RaceUiService;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

@Singleton
public final class PageNextAction extends AbstractPageAction {

    @Inject
    public PageNextAction(RaceUiService ui) {
        super(ui);
    }

    @Override
    protected int delta() {
        return 1;
    }
}
