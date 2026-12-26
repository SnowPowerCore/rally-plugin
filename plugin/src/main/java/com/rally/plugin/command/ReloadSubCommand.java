package com.rally.plugin.command;

import com.rally.infrastructure.item.ItemRegistry;
import com.rally.infrastructure.inv.InventoryLoader;
import com.rally.plugin.runtime.Messages;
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

    @Inject
    public ReloadSubCommand(Settings settings, Messages messages, ItemRegistry items, InventoryLoader inventories) {
        super("reload");
        this.settings = settings;
        this.messages = messages;
        this.items = items;
        this.inventories = inventories;
    }

    @Override
    public boolean execute(Player player, CommandSender sender, String[] args) {
        settings.reload();
        messages.reload();
        items.reload();
        inventories.reload();
        sender.sendMessage(messages.format("config_reloaded"));
        return true;
    }
}
