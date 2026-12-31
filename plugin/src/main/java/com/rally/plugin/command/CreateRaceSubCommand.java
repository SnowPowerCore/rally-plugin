package com.rally.plugin.command;

import com.rally.plugin.runtime.Messages;
import com.rally.plugin.runtime.RaceManager;
import com.rally.plugin.ui.RaceUiService;
import com.rally.plugin.ui.render.SetupRenderer;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/** {@code /rally create <name>} — creates the race and opens setup. */
@Singleton
public final class CreateRaceSubCommand extends RallySubCommand {

    private final RaceManager races;
    private final RaceUiService ui;
    private final Messages messages;

    @Inject
    public CreateRaceSubCommand(RaceManager races, RaceUiService ui, Messages messages) {
        super("create");
        this.races = races;
        this.ui = ui;
        this.messages = messages;
    }

    @Override
    public boolean execute(Player player, CommandSender sender, String[] args) {
        var loc = messages.forPlayer(player);
        if (args.length < 2) {
            sender.sendMessage(loc.format("usage_create"));
            return true;
        }
        String name = String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length));
        String id = RaceManager.normalize(name);
        if (races.create(name)) {
            // The creator becomes the race owner — only they manage the race.
            races.get(id)
                    .ifPresent(race -> {
                        race.setOwner(player.getUniqueId(), player.getName());
                        races.save(race);
                    });
            sender.sendMessage(loc.format("race_created", "{race}", name));
            ui.open(player, SetupRenderer.INVENTORY_ID, id, 0);
        } else {
            sender.sendMessage(loc.format("race_exists", "{race}", name));
        }
        return true;
    }
}
