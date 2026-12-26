package com.rally.plugin.command;

import com.rally.core.model.RaceDefinition;
import com.rally.infrastructure.parse.Materials;
import com.rally.plugin.runtime.Messages;
import com.rally.plugin.runtime.RaceAccess;
import com.rally.plugin.runtime.RaceManager;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * {@code /rally vehicle <race> <add|remove|clear|list|dismount> [type]} —
 * per-race mount configuration. Empty list = on foot and any mount allowed.
 */
@Singleton
public final class VehicleRaceSubCommand extends RallySubCommand {

    private final RaceManager races;
    private final Messages messages;

    @Inject
    public VehicleRaceSubCommand(RaceManager races, Messages messages) {
        super("vehicle");
        this.races = races;
        this.messages = messages;
    }

    @Override
    public boolean execute(Player player, CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage(messages.format("usage_vehicle"));
            return true;
        }
        RaceDefinition race = races.get(args[1]).orElse(null);
        if (race == null) {
            sender.sendMessage(messages.format("race_not_found", "{race}", args[1]));
            return true;
        }
        if (!RaceAccess.canManage(race, sender)) {
            return RaceAccess.deny(player, messages, race);
        }

        String action = args[2].toLowerCase(Locale.ROOT);
        switch (action) {
            case "add" -> addVehicle(sender, race, args);
            case "remove" -> removeVehicle(sender, race, args);
            case "clear" -> {
                race.clearVehicles();
                races.save(race);
                sender.sendMessage(messages.format("vehicles_cleared", "{race}", race.name()));
            }
            case "dismount" -> {
                race.setCancelOnDismount(!race.isCancelOnDismount());
                races.save(race);
                sender.sendMessage(messages.format(race.isCancelOnDismount() ? "dismount_cancel_on" : "dismount_cancel_off",
                    "{race}", race.name()));
            }
            case "list" -> listVehicles(sender, race);
            default -> sender.sendMessage(messages.format("usage_vehicle"));
        }
        return true;
    }

    private void addVehicle(CommandSender sender, RaceDefinition race, String[] args) {
        if (args.length < 4) {
            sender.sendMessage(messages.format("usage_vehicle"));
            return;
        }
        Optional<EntityType> type = Materials.entityType(args[3]);
        if (type.isEmpty()) {
            sender.sendMessage(messages.format("vehicle_unknown", "{type}", args[3]));
            return;
        }
        sender.sendMessage(race.addVehicle(type.get().name())
            ? messages.format("vehicle_added", "{type}", type.get().name(), "{race}", race.name())
            : messages.format("vehicle_exists", "{type}", type.get().name()));
        races.save(race);
    }

    private void removeVehicle(CommandSender sender, RaceDefinition race, String[] args) {
        if (args.length < 4) {
            sender.sendMessage(messages.format("usage_vehicle"));
            return;
        }
        sender.sendMessage(race.removeVehicle(args[3])
            ? messages.format("vehicle_removed", "{type}", args[3].toUpperCase(Locale.ROOT))
            : messages.format("vehicle_not_listed", "{type}", args[3].toUpperCase(Locale.ROOT)));
        races.save(race);
    }

    private void listVehicles(CommandSender sender, RaceDefinition race) {
        if (race.vehicles().isEmpty()) {
            sender.sendMessage(messages.format("vehicle_list_any", "{race}", race.name()));
            return;
        }
        sender.sendMessage(messages.format("vehicle_list_header",
            "{race}", race.name(), "{types}", String.join(", ", race.vehicles())));
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        if (args.length == 2) {
            return races.all().keySet().stream()
                .filter(id -> id.startsWith(args[1].toLowerCase()))
                .toList();
        }
        if (args.length == 3) {
            return List.of("add", "remove", "clear", "list", "dismount").stream()
                .filter(a -> a.startsWith(args[2].toLowerCase()))
                .toList();
        }
        if (args.length == 4 && (args[2].equalsIgnoreCase("add") || args[2].equalsIgnoreCase("remove"))) {
            String prefix = args[3].toUpperCase(Locale.ROOT);
            return java.util.Arrays.stream(EntityType.values())
                .map(Enum::name)
                .filter(name -> name.startsWith(prefix))
                .filter(name -> name.matches("[A-Z_]+"))
                .toList();
        }
        return List.of();
    }
}
