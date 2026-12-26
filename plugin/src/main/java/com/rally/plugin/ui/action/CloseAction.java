package com.rally.plugin.ui.action;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/** Closes the editor inventory. */
@Singleton
public final class CloseAction implements EditorAction {

    @Inject
    public CloseAction() {
    }

    @Override
    public void execute(EditorActionContext context) {
        context.player().closeInventory();
    }
}
