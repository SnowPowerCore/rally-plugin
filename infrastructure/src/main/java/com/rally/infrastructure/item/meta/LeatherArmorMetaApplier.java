package com.rally.infrastructure.item.meta;

import com.google.gson.JsonObject;
import org.bukkit.Color;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;

/** {@code meta.type: "leatherarmor"} with {@code color} as #RRGGBB or {r,g,b}. */
public final class LeatherArmorMetaApplier implements ItemMetaApplier {

    @Override
    public String type() {
        return "leatherarmor";
    }

    @Override
    public void apply(ItemStack stack, ItemMeta meta, JsonObject metaBlock) {
        if (meta instanceof LeatherArmorMeta armor && metaBlock.has("color")) {
            Color color = parseColor(metaBlock.get("color").getAsString());
            if (color != null) {
                armor.setColor(color);
            }
        }
    }

    private Color parseColor(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim();
        if (value.startsWith("#") && value.length() == 7) {
            try {
                return Color.fromRGB(Integer.parseInt(value.substring(1), 16));
            } catch (NumberFormatException e) {
                return null;
            }
        }
        if (value.matches("\\{\\s*\\d+\\s*,\\s*\\d+\\s*,\\s*\\d+\\s*\\}")) {
            String[] parts = value.replaceAll("[{} ]", "").split(",");
            return Color.fromRGB(
                    Integer.parseInt(parts[0]),
                    Integer.parseInt(parts[1]),
                    Integer.parseInt(parts[2]));
        }
        return null;
    }
}
