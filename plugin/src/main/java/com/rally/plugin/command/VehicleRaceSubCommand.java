package com.rally.plugin.command;

import com.rally.core.model.RaceDefinition;
import com.rally.infrastructure.parse.Materials;
import com.rally.plugin.runtime.Messages;
import com.rally.plugin.runtime.RaceAccess;
import com.rally.plugin.runtime.RaceManager;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;

/**
 * {@code /rally vehicle <race> <add|remove|clear|list|dismount> [type]} — per-race mount
 * configuration. Empty list = on foot and any mount allowed.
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
        var loc = messages.forPlayer(player);
        if (args.length < 3) {
            sender.sendMessage(loc.format("usage_vehicle"));
            return true;
        }
        RaceDefinition race = races.get(args[1]).orElse(null);
        if (race == null) {
            sender.sendMessage(loc.format("race_not_found", "{race}", args[1]));
            return true;
        }
        if (!RaceAccess.canManage(race, sender)) {
            return RaceAccess.deny(player, messages, race);
        }

        String action = args[2].toLowerCase(Locale.ROOT);
        switch (action) {
            case "add" -> addVehicle(sender, loc, race, args);
            case "remove" -> removeVehicle(sender, loc, race, args);
            case "clear" -> {
                race.clearVehicles();
                races.save(race);
                sender.sendMessage(loc.format("vehicles_cleared", "{race}", race.name()));
            }
            case "dismount" -> {
                race.setCancelOnDismount(!race.isCancelOnDismount());
                races.save(race);
                sender.sendMessage(
                        loc.format(
                                race.isCancelOnDismount()
                                        ? "dismount_cancel_on"
                                        : "dismount_cancel_off",
                                "{race}",
                                race.name()));
            }
            case "list" -> listVehicles(sender, loc, race);
            default -> sender.sendMessage(loc.format("usage_vehicle"));
        }
        return true;
    }

    private void addVehicle(
            CommandSender sender, Messages.Localized loc, RaceDefinition race, String[] args) {
        if (args.length < 4) {
            sender.sendMessage(loc.format("usage_vehicle"));
            return;
        }
        Optional<EntityType> type = Materials.entityType(args[3]);
        if (type.isEmpty()) {
            sender.sendMessage(loc.format("vehicle_unknown", "{type}", args[3]));
            return;
        }
        sender.sendMessage(
                race.addVehicle(type.get().name())
                        ? loc.format(
                                "vehicle_added", "{type}", type.get().name(), "{race}", race.name())
                        : loc.format("vehicle_exists", "{type}", type.get().name()));
        races.save(race);
    }

    private void removeVehicle(
            CommandSender sender, Messages.Localized loc, RaceDefinition race, String[] args) {
        if (args.length < 4) {
            sender.sendMessage(loc.format("usage_vehicle"));
            return;
        }
        sender.sendMessage(
                race.removeVehicle(args[3])
                        ? loc.format("vehicle_removed", "{type}", args[3].toUpperCase(Locale.ROOT))
                        : loc.format(
                                "vehicle_not_listed", "{type}", args[3].toUpperCase(Locale.ROOT)));
        races.save(race);
    }

    private void listVehicles(CommandSender sender, Messages.Localized loc, RaceDefinition race) {
        if (race.vehicles().isEmpty()) {
            sender.sendMessage(loc.format("vehicle_list_any", "{race}", race.name()));
            return;
        }
        sender.sendMessage(
                loc.format(
                        "vehicle_list_header",
                        "{race}",
                        race.name(),
                        "{types}",
                        String.join(", ", race.vehicles())));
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
        if (args.length == 4
                && (args[2].equalsIgnoreCase("add") || args[2].equalsIgnoreCase("remove"))) {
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
