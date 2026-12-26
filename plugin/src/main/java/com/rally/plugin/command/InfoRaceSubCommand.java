package com.rally.plugin.command;

import com.rally.core.TimeFormat;
import com.rally.core.model.MarkerLine;
import com.rally.core.model.RaceDefinition;
import com.rally.core.model.RaceRun;
import com.rally.plugin.runtime.Messages;
import com.rally.plugin.runtime.RaceManager;
import com.rally.plugin.runtime.run.RaceRunService;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

@Singleton
public final class InfoRaceSubCommand extends RallySubCommand {

    private final RaceManager races;
    private final RaceRunService runs;
    private final Messages messages;

    @Inject
    public InfoRaceSubCommand(RaceManager races, RaceRunService runs, Messages messages) {
        super("info");
        this.races = races;
        this.runs = runs;
        this.messages = messages;
    }

    @Override
    public boolean execute(Player player, CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(messages.format("usage_info"));
            return true;
        }
        RaceDefinition race = races.get(args[1]).orElse(null);
        if (race == null) {
            sender.sendMessage(messages.format("race_not_found", "{race}", args[1]));
            return true;
        }

        sender.sendMessage(messages.format("info_header", "{race}", race.name(), "{id}", race.id()));
        race.startLine().flatMap(line -> line.blocks().stream().findFirst()).ifPresentOrElse(
            block -> sender.sendMessage(messages.format("info_start", "{pos}", block.toString())),
            () -> sender.sendMessage(messages.format("info_missing", "{kind}", "start")));
        race.finishLine().flatMap(line -> line.blocks().stream().findFirst()).ifPresentOrElse(
            block -> sender.sendMessage(messages.format("info_finish", "{pos}", block.toString())),
            () -> sender.sendMessage(messages.format("info_missing", "{kind}", "finish")));
        for (MarkerLine line : race.checkpointLines()) {
            sender.sendMessage(messages.format("info_checkpoint",
                "{index}", String.valueOf(line.index() + 1),
                "{blocks}", String.valueOf(line.blocks().size())));
        }
        sender.sendMessage(messages.format("info_vehicles",
            "{types}", race.vehicles().isEmpty() ? "any (incl. on foot)" : String.join(", ", race.vehicles())));
        sender.sendMessage(messages.format("info_cancel_on_dismount",
            "{value}", String.valueOf(race.isCancelOnDismount())));
        for (RaceRun run : runs.activeRuns(race.id())) {
            sender.sendMessage(messages.format("info_active_run",
                "{player}", run.racerName(),
                "{time}", TimeFormat.format(run.elapsedAt(System.currentTimeMillis()))));
        }
        return true;
    }

    @Override
    public java.util.List<String> tabComplete(CommandSender sender, String[] args) {
        return races.all().keySet().stream()
            .filter(id -> id.startsWith(args.length > 1 ? args[1].toLowerCase() : ""))
            .toList();
    }
}
