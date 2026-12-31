package com.rally.plugin.command;

import com.rally.plugin.runtime.Messages;
import com.rally.plugin.runtime.RaceAccess;
import com.rally.plugin.runtime.RaceManager;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.List;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/** {@code /rally leaderboard <race> [on|off]} — sidebar toggle; data lives in /rally stats. */
@Singleton
public final class LeaderboardRaceSubCommand extends RallySubCommand {

    private final RaceManager races;
    private final Messages messages;

    @Inject
    public LeaderboardRaceSubCommand(RaceManager races, Messages messages) {
        super("leaderboard");
        this.races = races;
        this.messages = messages;
    }

    @Override
    public boolean execute(Player player, CommandSender sender, String[] args) {
        var loc = messages.forPlayer(player);
        if (args.length < 2) {
            sender.sendMessage(loc.format("usage_leaderboard"));
            return true;
        }
        var race = races.get(args[1]).orElse(null);
        if (race == null) {
            sender.sendMessage(loc.format("race_not_found", "{race}", args[1]));
            return true;
        }
        if (!RaceAccess.canManage(race, sender)) {
            return RaceAccess.deny(player, messages, race);
        }

        if (args.length >= 3) {
            String mode = args[2].toLowerCase();
            if (mode.equals("on") || mode.equals("off")) {
                race.setLeaderboardEnabled(mode.equals("on"));
                races.save(race);
                sender.sendMessage(
                        loc.format(
                                mode.equals("on") ? "leaderboard_on" : "leaderboard_off",
                                "{race}",
                                race.name()));
            } else {
                sender.sendMessage(loc.format("usage_leaderboard"));
            }
        }
        sender.sendMessage(loc.format("leaderboard_stats_hint", "{race}", race.name()));
        return true;
    }

    @Override
    public java.util.List<String> tabComplete(CommandSender sender, String[] args) {
        if (args.length == 2) {
            return races.all().keySet().stream()
                    .filter(id -> id.startsWith(args[1].toLowerCase()))
                    .toList();
        }
        if (args.length == 3) {
            return List.of("on", "off");
        }
        return List.of();
    }
}
