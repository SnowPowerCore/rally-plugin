package com.rally.plugin.command;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Shared registry of {@code /rally} subcommands so help can enumerate them
 * without a circular dependency on RallyCommand.
 */
@Singleton
public final class SubCommandRegistry {

    private final Map<String, RallySubCommand> subCommands = new LinkedHashMap<>();

    @Inject
    public SubCommandRegistry() {
    }

    public void register(RallySubCommand subCommand) {
        subCommands.put(subCommand.name(), subCommand);
    }

    public RallySubCommand byName(String name) {
        return subCommands.get(name);
    }

    public List<String> names() {
        return List.copyOf(subCommands.keySet());
    }
}
