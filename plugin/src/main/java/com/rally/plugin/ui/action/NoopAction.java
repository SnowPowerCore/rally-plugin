package com.rally.plugin.ui.action;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/** Explicit no-op for items that are display-only. */
@Singleton
public final class NoopAction implements EditorAction {

    @Inject
    public NoopAction() {
    }

    @Override
    public void execute(EditorActionContext context) {
    }
}
