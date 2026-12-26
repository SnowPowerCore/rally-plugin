package com.rally.plugin.ui.action;

import com.rally.plugin.ui.RaceUiService;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

@Singleton
public final class PagePrevAction extends AbstractPageAction {

    @Inject
    public PagePrevAction(RaceUiService ui) {
        super(ui);
    }

    @Override
    protected int delta() {
        return -1;
    }
}
