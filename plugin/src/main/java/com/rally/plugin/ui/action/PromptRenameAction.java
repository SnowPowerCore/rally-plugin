package com.rally.plugin.ui.action;

import com.rally.plugin.runtime.prompt.ChatPromptManager;
import com.rally.plugin.runtime.prompt.RenameRacePrompt;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/** Arms the chat capture for renaming the race. */
@Singleton
public final class PromptRenameAction implements EditorAction {

    private final ChatPromptManager prompts;
    private final RenameRacePrompt prompt;

    @Inject
    public PromptRenameAction(ChatPromptManager prompts, RenameRacePrompt prompt) {
        this.prompts = prompts;
        this.prompt = prompt;
    }

    @Override
    public void execute(EditorActionContext context) {
        prompts.begin(context.player(), context.raceId(), prompt);
    }
}
