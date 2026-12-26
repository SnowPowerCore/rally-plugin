package com.rally.plugin.ui.action;

/**
 * One editor click behavior (omega-interactable's InteractableAction
 * pattern): classes are resolved by name from the item's PDC action and
 * instantiated through Guice, so each action is a self-contained unit.
 */
public interface EditorAction {

    void execute(EditorActionContext context);
}
