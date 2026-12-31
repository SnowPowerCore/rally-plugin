package com.rally.plugin.command;

import com.rally.infrastructure.inv.InventoryLoader;
import com.rally.infrastructure.item.ItemRegistry;
import com.rally.plugin.runtime.Messages;
import com.rally.plugin.runtime.RaceManager;
import com.rally.plugin.runtime.Settings;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

@Singleton
public final class ReloadSubCommand extends RallySubCommand {

    private final Settings settings;
    private final Messages messages;
    private final ItemRegistry items;
    private final InventoryLoader inventories;
    private final RaceManager races;

    @Inject
    public ReloadSubCommand(
            Settings settings,
            Messages messages,
            ItemRegistry items,
            InventoryLoader inventories,
            RaceManager races) {
        super("reload");
        this.settings = settings;
        this.messages = messages;
        this.items = items;
        this.inventories = inventories;
        this.races = races;
    }

    @Override
    public boolean execute(Player player, CommandSender sender, String[] args) {
        settings.reload();
        messages.reload();
        items.reload();
        inventories.reload();
        // Definitions re-read from disk: a race whose folder was removed
        // from races/ is dropped from memory (change listeners clean up its
        // markers, lights, runs and countdown).
        races.load();
        sender.sendMessage(messages.forPlayer(player).format("config_reloaded"));
        return true;
    }
}
