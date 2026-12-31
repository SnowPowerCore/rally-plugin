package com.rally.plugin.command;

import com.rally.plugin.runtime.Messages;
import com.rally.plugin.runtime.RaceManager;
import com.rally.plugin.ui.RaceUiService;
import com.rally.plugin.ui.render.StatsRenderer;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/** {@code /rally stats <race>} — results overview in a dedicated inventory. */
@Singleton
public final class StatsRaceSubCommand extends RallySubCommand {

    private final RaceManager races;
    private final RaceUiService ui;
    private final Messages messages;

    @Inject
    public StatsRaceSubCommand(RaceManager races, RaceUiService ui, Messages messages) {
        super("stats");
        this.races = races;
        this.ui = ui;
        this.messages = messages;
    }

    @Override
    public boolean execute(Player player, CommandSender sender, String[] args) {
        var loc = messages.forPlayer(player);
        if (args.length < 2) {
            sender.sendMessage(loc.format("usage_stats"));
            return true;
        }
        races.get(args[1])
                .ifPresentOrElse(
                        race -> ui.open(player, StatsRenderer.INVENTORY_ID, race.id(), 0),
                        () -> sender.sendMessage(loc.format("race_not_found", "{race}", args[1])));
        return true;
    }

    @Override
    public java.util.List<String> tabComplete(CommandSender sender, String[] args) {
        return races.all().keySet().stream()
                .filter(id -> id.startsWith(args.length > 1 ? args[1].toLowerCase() : ""))
                .toList();
    }
}
