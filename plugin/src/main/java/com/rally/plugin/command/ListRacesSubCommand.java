package com.rally.plugin.command;

import com.rally.plugin.runtime.Messages;
import com.rally.plugin.runtime.RaceManager;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

@Singleton
public final class ListRacesSubCommand extends RallySubCommand {

    private final RaceManager races;
    private final Messages messages;

    @Inject
    public ListRacesSubCommand(RaceManager races, Messages messages) {
        super("list");
        this.races = races;
        this.messages = messages;
    }

    @Override
    public boolean execute(Player player, CommandSender sender, String[] args) {
        var loc = messages.forPlayer(player);
        sender.sendMessage(
                loc.format("race_list_header", "{count}", String.valueOf(races.all().size())));
        races.all()
                .values()
                .forEach(race ->
                        sender.sendMessage(
                                loc.format(
                                        "race_list_entry",
                                        "{race}",
                                        race.name(),
                                        "{id}",
                                        race.id(),
                                        "{checkpoints}",
                                        String.valueOf(race.checkpointCount()),
                                        "{stage}",
                                        loc.stage(race.stage()))));
        return true;
    }
}
