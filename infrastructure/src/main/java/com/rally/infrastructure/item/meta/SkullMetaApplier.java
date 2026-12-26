package com.rally.infrastructure.item.meta;

import com.google.gson.JsonObject;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

/** {@code meta.type: "skull"} with {@code owner}. */
public final class SkullMetaApplier implements ItemMetaApplier {

    @Override
    public String type() {
        return "skull";
    }

    @Override
    public void apply(ItemStack stack, ItemMeta meta, JsonObject metaBlock) {
        if (meta instanceof SkullMeta skull && metaBlock.has("owner")) {
            String owner = metaBlock.get("owner").getAsString();
            if (owner != null && !owner.isBlank()) {
                skull.setOwningPlayer(org.bukkit.Bukkit.getOfflinePlayer(owner));
            }
        }
    }
}
