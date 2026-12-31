package com.rally.plugin.runtime.prompt;

import com.rally.core.model.RaceDefinition;
import com.rally.plugin.runtime.Messages;
import com.rally.plugin.runtime.RaceManager;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.bukkit.entity.Player;

@Singleton
public final class RenameRacePrompt implements ChatPrompt {

    private final RaceManager races;
    private final Messages messages;

    @Inject
    public RenameRacePrompt(RaceManager races, Messages messages) {
        this.races = races;
        this.messages = messages;
    }

    @Override
    public String handle(Player player, String raceId, String input) {
        var loc = messages.forPlayer(player);
        if (races.rename(raceId, input)) {
            player.sendMessage(
                    loc.format(
                            "race_renamed",
                            "{race}",
                            races.get(raceId).map(RaceDefinition::name).orElse(input)));
        } else {
            player.sendMessage(loc.format("rename_failed"));
        }
        return "rally_setup";
    }

    @Override
    public String reopenInventoryId() {
        return "rally_setup";
    }
}
