package com.rally.plugin.command;

import com.rally.plugin.runtime.Messages;
import com.rally.plugin.runtime.RaceAccess;
import com.rally.plugin.runtime.RaceManager;
import com.rally.plugin.runtime.stage.RaceStageService;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.List;
import java.util.Locale;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/** {@code /rally stage <race> <ready|start|stop|setup>} — explicit stage switch. */
@Singleton
public final class StageRaceSubCommand extends RallySubCommand {

    private final RaceManager races;
    private final RaceStageService stages;
    private final Messages messages;

    @Inject
    public StageRaceSubCommand(RaceManager races, RaceStageService stages, Messages messages) {
        super("stage");
        this.races = races;
        this.stages = stages;
        this.messages = messages;
    }

    @Override
    public boolean execute(Player player, CommandSender sender, String[] args) {
        var loc = messages.forPlayer(player);
        if (args.length < 3) {
            sender.sendMessage(loc.format("usage_stage"));
            return true;
        }
        var target = races.get(RaceManager.normalize(args[1])).orElse(null);
        if (target == null) {
            sender.sendMessage(loc.format("race_not_found", "{race}", args[1]));
            return true;
        }
        if (!RaceAccess.canManage(target, sender)) {
            return RaceAccess.deny(player, messages, target);
        }
        String action = args[2].toLowerCase(Locale.ROOT);
        boolean ok =
                switch (action) {
                    case "ready" -> stages.toReady(player, RaceManager.normalize(args[1]));
                    case "start" -> stages.toRunning(player, RaceManager.normalize(args[1]));
                    case "stop" -> stages.stop(player, RaceManager.normalize(args[1]));
                    case "setup" -> stages.toSetup(player, RaceManager.normalize(args[1]));
                    default -> {
                        sender.sendMessage(loc.format("usage_stage"));
                        yield false;
                    }
                };
        if (ok) {
            races.get(RaceManager.normalize(args[1]))
                    .ifPresent(race ->
                            sender.sendMessage(
                                    loc.format(
                                            "stage_changed",
                                            "{race}",
                                            race.name(),
                                            "{stage}",
                                            loc.stage(race.stage()))));
        }
        return true;
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        if (args.length == 2) {
            return races.all().keySet().stream()
                    .filter(id -> id.startsWith(args[1].toLowerCase()))
                    .toList();
        }
        if (args.length == 3) {
            return List.of("ready", "start", "stop", "setup");
        }
        return List.of();
    }
}
