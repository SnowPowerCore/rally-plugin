package com.rally.plugin.command;

import com.rally.plugin.runtime.Messages;
import com.rally.plugin.runtime.RaceAccess;
import com.rally.plugin.runtime.RaceManager;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

@Singleton
public final class DeleteRaceSubCommand extends RallySubCommand {

    private final RaceManager races;
    private final Messages messages;

    @Inject
    public DeleteRaceSubCommand(RaceManager races, Messages messages) {
        super("delete");
        this.races = races;
        this.messages = messages;
    }

    @Override
    public boolean execute(Player player, CommandSender sender, String[] args) {
        var loc = messages.forPlayer(player);
        if (args.length < 2) {
            sender.sendMessage(loc.format("usage_delete"));
            return true;
        }
        String id = RaceManager.normalize(args[1]);
        var race = races.get(id).orElse(null);
        if (race == null) {
            sender.sendMessage(loc.format("race_not_found", "{race}", args[1]));
            return true;
        }
        if (!RaceAccess.canManage(race, sender)) {
            return RaceAccess.deny(player, messages, race);
        }
        sender.sendMessage(
                races.delete(id)
                        ? loc.format("race_deleted", "{race}", id)
                        : loc.format("race_not_found", "{race}", args[1]));
        return true;
    }

    @Override
    public java.util.List<String> tabComplete(CommandSender sender, String[] args) {
        return races.all().keySet().stream()
                .filter(id -> id.startsWith(args.length > 1 ? args[1].toLowerCase() : ""))
                .toList();
    }
}
