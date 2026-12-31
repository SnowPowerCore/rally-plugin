package com.rally.plugin.command;

import com.rally.infrastructure.storage.ResultsRepository;
import com.rally.plugin.runtime.Messages;
import com.rally.plugin.runtime.RaceAccess;
import com.rally.plugin.runtime.RaceManager;
import com.rally.plugin.runtime.run.RaceRunService;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

@Singleton
public final class ResetRaceSubCommand extends RallySubCommand {

    private final RaceManager races;
    private final RaceRunService runs;
    private final ResultsRepository results;
    private final Messages messages;

    @Inject
    public ResetRaceSubCommand(
            RaceManager races, RaceRunService runs, ResultsRepository results, Messages messages) {
        super("reset");
        this.races = races;
        this.runs = runs;
        this.results = results;
        this.messages = messages;
    }

    @Override
    public boolean execute(Player player, CommandSender sender, String[] args) {
        var loc = messages.forPlayer(player);
        if (args.length < 2) {
            sender.sendMessage(loc.format("usage_reset"));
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
        runs.clearRace(id);
        results.save(id, java.util.List.of());
        sender.sendMessage(loc.format("results_cleared", "{race}", id));
        return true;
    }

    @Override
    public java.util.List<String> tabComplete(CommandSender sender, String[] args) {
        return races.all().keySet().stream()
                .filter(id -> id.startsWith(args.length > 1 ? args[1].toLowerCase() : ""))
                .toList();
    }
}
