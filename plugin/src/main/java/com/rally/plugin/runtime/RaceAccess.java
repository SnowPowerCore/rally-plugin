package com.rally.plugin.runtime;

import com.rally.core.model.RaceDefinition;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * Ownership gate shared by every race-mutating entry point (subcommands and editor clicks): owned
 * races answer to their owner only, legacy owner-less races stay open, console passes.
 */
public final class RaceAccess {

    private RaceAccess() {}

    public static boolean canManage(RaceDefinition race, CommandSender sender) {
        boolean player = sender instanceof Player;
        return race.isManageableBy(player ? ((Player) sender).getUniqueId() : null, !player);
    }

    /** Sends the standard denial for a non-owner; always returns true (handled). */
    public static boolean deny(
            Player viewer, com.rally.plugin.runtime.Messages messages, RaceDefinition race) {
        viewer.sendMessage(
                messages.forPlayer(viewer)
                        .format(
                                "not_race_owner",
                                "{race}",
                                race.name(),
                                "{owner}",
                                race.ownerName() == null ? "unknown" : race.ownerName()));
        return true;
    }
}
