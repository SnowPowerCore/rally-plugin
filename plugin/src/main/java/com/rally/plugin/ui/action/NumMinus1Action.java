package com.rally.plugin.ui.action;

import com.rally.plugin.runtime.RaceManager;
import com.rally.plugin.ui.RaceUiService;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

@Singleton
public final class NumMinus1Action extends AbstractNumberAdjustAction {

    @Inject
    public NumMinus1Action(RaceManager races, RaceUiService ui) {
        super(races, ui);
    }

    @Override
    protected int delta() {
        return -1;
    }
}
