package com.rally.plugin.command;

import com.rally.plugin.runtime.Messages;
import com.rally.plugin.runtime.RaceManager;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * {@code /rally} root command; routes to subcommand units.
 */
@Singleton
public final class RallyCommand implements CommandExecutor, TabCompleter {

    private final Map<String, RallySubCommand> subCommands = new LinkedHashMap<>();
    private final SubCommandRegistry registry;
    private final Messages messages;

    @Inject
    public RallyCommand(Messages messages, RaceManager races, SubCommandRegistry registry,
                        CreateRaceSubCommand create,
                        DeleteRaceSubCommand delete, EditRaceSubCommand edit,
                        InfoRaceSubCommand info, ListRacesSubCommand list, LeaderboardRaceSubCommand leaderboard,
                        VehicleRaceSubCommand vehicle, StageRaceSubCommand stage,
                        StatsRaceSubCommand stats, HelpSubCommand help,
                        ResetRaceSubCommand reset, ReloadSubCommand reload,
                        ContinueRaceSubCommand continueRace) {
        this.messages = messages;
        this.registry = registry;
        register(create);
        register(delete);
        register(edit);
        register(info);
        register(list);
        register(leaderboard);
        register(vehicle);
        register(stage);
        register(stats);
        register(help);
        register(reset);
        register(reload);
        register(continueRace);
    }

    private void register(RallySubCommand subCommand) {
        subCommands.put(subCommand.name(), subCommand);
        registry.register(subCommand);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sender.sendMessage(messages.format("usage"));
            return true;
        }
        String key = args[0].toLowerCase(Locale.ROOT);
        RallySubCommand subCommand = subCommands.get(key);
        if (subCommand == null) {
            sender.sendMessage(messages.format("unknown_subcommand", "{sub}", args[0]));
            return true;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage(messages.format("players_only"));
            return true;
        }
        subCommand.execute(player, sender, args);
        return true;
    }    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return subCommands.keySet().stream()
                .filter(name -> name.startsWith(args[0].toLowerCase(Locale.ROOT)))
                .toList();
        }
        if (args.length >= 2) {
            RallySubCommand subCommand = subCommands.get(args[0].toLowerCase(Locale.ROOT));
            if (subCommand != null) {
                return subCommand.tabComplete(sender, args);
            }
        }
        return List.of();
    }
}
