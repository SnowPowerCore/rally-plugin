package com.rally.plugin.command;

import com.rally.plugin.runtime.Messages;
import com.rally.plugin.runtime.RaceAccess;
import com.rally.plugin.runtime.RaceManager;
import com.rally.plugin.ui.RaceUiService;
import com.rally.plugin.ui.render.SetupRenderer;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

@Singleton
public final class EditRaceSubCommand extends RallySubCommand {

    private final RaceManager races;
    private final RaceUiService editorUi;
    private final Messages messages;

    @Inject
    public EditRaceSubCommand(RaceManager races, RaceUiService editorUi, Messages messages) {
        super("edit");
        this.races = races;
        this.editorUi = editorUi;
        this.messages = messages;
    }

    @Override
    public boolean execute(Player player, CommandSender sender, String[] args) {
        var loc = messages.forPlayer(player);
        if (args.length < 2) {
            sender.sendMessage(loc.format("usage_edit"));
            return true;
        }
        races.get(args[1])
                .ifPresentOrElse(
                        race -> {
                            if (!RaceAccess.canManage(race, sender)) {
                                RaceAccess.deny(player, messages, race);
                                return;
                            }
                            editorUi.open(player, SetupRenderer.INVENTORY_ID, race.id(), 0);
                        },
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
