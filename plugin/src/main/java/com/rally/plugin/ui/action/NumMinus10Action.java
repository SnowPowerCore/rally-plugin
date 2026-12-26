package com.rally.plugin.ui.action;

import com.rally.plugin.runtime.RaceManager;
import com.rally.plugin.ui.RaceUiService;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

@Singleton
public final class NumMinus10Action extends AbstractNumberAdjustAction {

    @Inject
    public NumMinus10Action(RaceManager races, RaceUiService ui) {
        super(races, ui);
    }

    @Override
    protected int delta() {
        return -10;
    }
}
