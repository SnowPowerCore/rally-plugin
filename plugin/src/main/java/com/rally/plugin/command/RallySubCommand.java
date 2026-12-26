package com.rally.plugin.command;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * One subcommand of {@code /rally}. Unit of logic: parse, validate, act.
 */
public abstract class RallySubCommand {

    private final String name;

    protected RallySubCommand(String name) {
        this.name = name;
    }

    public final String name() {
        return name;
    }

    public abstract boolean execute(Player player, CommandSender sender, String[] args);

    public java.util.List<String> tabComplete(CommandSender sender, String[] args) {
        return java.util.List.of();
    }
}
