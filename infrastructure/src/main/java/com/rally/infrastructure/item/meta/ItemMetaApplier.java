package com.rally.infrastructure.item.meta;

import com.google.gson.JsonObject;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * Applies one typed {@code meta} block of an item definition to the item's meta. Implementations
 * are keyed by {@code meta.type}.
 */
public interface ItemMetaApplier {

    String type();

    void apply(ItemStack stack, ItemMeta meta, JsonObject metaBlock);
}
