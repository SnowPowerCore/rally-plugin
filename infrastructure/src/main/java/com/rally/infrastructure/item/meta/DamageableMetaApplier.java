package com.rally.infrastructure.item.meta;

import com.google.gson.JsonObject;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;

/** {@code meta.type: "damageable"} with {@code damage}. */
public final class DamageableMetaApplier implements ItemMetaApplier {

    @Override
    public String type() {
        return "damageable";
    }

    @Override
    public void apply(ItemStack stack, ItemMeta meta, JsonObject metaBlock) {
        if (meta instanceof Damageable damageable && metaBlock.has("damage")) {
            damageable.setDamage(Math.max(0, metaBlock.get("damage").getAsInt()));
        }
    }
}
