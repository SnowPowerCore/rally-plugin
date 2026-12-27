package com.rally.plugin.command;

import com.rally.plugin.runtime.Messages;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * {@code /rally help [command]} — short description of every command, or a
 * detailed page for one command. Descriptions live in messages.json
 * ({@code help_short_<cmd>}, {@code help_detail_<cmd>}).
 */
@Singleton
public final class HelpSubCommand extends RallySubCommand {

    private final SubCommandRegistry registry;
    private final Messages messages;

    @Inject
    public HelpSubCommand(SubCommandRegistry registry, Messages messages) {
        super("help");
        this.registry = registry;
        this.messages = messages;
    }

    @Override
    public boolean execute(Player player, CommandSender sender, String[] args) {
        if (args.length >= 2) {
            RallySubCommand subCommand = registry.byName(args[1].toLowerCase());
            if (subCommand == null) {
                sender.sendMessage(messages.format("help_unknown", "{cmd}", args[1]));
                return true;
            }
            String detailKey = "help_detail_" + subCommand.name();
            sender.sendMessage(messages.format("help_detail_header", "{cmd}", subCommand.name()));
            sender.sendMessage(messages.format("usage_" + subCommand.name()));
            if (messages.has(detailKey)) {
                for (String line : messages.text(detailKey).split("\\\\n|\\n")) {
                    sender.sendMessage(messages.format("help_detail_line", "{line}", line));
                }
            }
            return true;
        }

        sender.sendMessage(messages.format("help_header"));
        for (String name : registry.names()) {
            String key = "help_short_" + name;
            if (messages.has(key)) {
                sender.sendMessage(messages.format("help_entry", "{cmd}", name, "{desc}", messages.text(key)));
            }
        }
        sender.sendMessage(messages.format("help_footer"));
        return true;
    }

    @Override
    public java.util.List<String> tabComplete(CommandSender sender, String[] args) {
        if (args.length == 2) {
            String prefix = args[1].toLowerCase();
            return registry.names().stream()
                .filter(name -> name.startsWith(prefix))
                .toList();
        }
        return java.util.List.of();
    }
}
