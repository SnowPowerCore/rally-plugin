package com.rally.plugin.command;

import com.rally.core.model.RaceStage;
import com.rally.plugin.runtime.Messages;
import com.rally.plugin.runtime.RaceAccess;
import com.rally.plugin.runtime.RaceManager;
import com.rally.plugin.runtime.stage.RaceStageService;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;

/** {@code /rally continue <race>} — owner resumes a paused race. */
@Singleton
public final class ContinueRaceSubCommand extends RallySubCommand {

    private final RaceManager races;
    private final RaceStageService stages;
    private final Messages messages;

    @Inject
    public ContinueRaceSubCommand(RaceManager races, RaceStageService stages, Messages messages) {
        super("continue");
        this.races = races;
        this.stages = stages;
        this.messages = messages;
    }

    @Override
    public boolean execute(Player player, CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(messages.format("usage_continue"));
            return true;
        }
        var race = races.get(args[1]).orElse(null);
        if (race == null) {
            sender.sendMessage(messages.format("race_not_found", "{race}", args[1]));
            return true;
        }
        if (!RaceAccess.canManage(race, sender)) {
            return RaceAccess.deny(player, messages, race);
        }
        if (race.stage() != RaceStage.PAUSED) {
            sender.sendMessage(messages.format("race_not_paused", "{race}", race.name()));
            return true;
        }
        stages.resumeFromPause(player, race.id());
        return true;
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        if (args.length == 2) {
            return races.all().keySet().stream()
                .filter(id -> id.startsWith(args[1].toLowerCase()))
                .toList();
        }
        return List.of();
    }
}
