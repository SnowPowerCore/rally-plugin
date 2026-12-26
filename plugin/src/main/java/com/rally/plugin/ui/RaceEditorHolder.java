package com.rally.plugin.ui;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

/**
 * Holder for all rally editor inventories: which layout, which race, and the
 * current page for paginated lists.
 */
public final class RaceEditorHolder implements InventoryHolder {

    private final String layoutId;
    private final String raceId;
    private final String arg;
    private int page;
    private Inventory inventory;

    public RaceEditorHolder(String layoutId, String raceId, int page) {
        this(layoutId, raceId, page, null);
    }

    public RaceEditorHolder(String layoutId, String raceId, int page, String arg) {
        this.layoutId = layoutId;
        this.raceId = raceId;
        this.page = page;
        this.arg = arg;
    }

    public String arg() {
        return arg;
    }

    public String layoutId() {
        return layoutId;
    }

    public String raceId() {
        return raceId;
    }

    public int page() {
        return page;
    }

    public void setPage(int page) {
        this.page = page;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    void setInventory(Inventory inventory) {
        this.inventory = inventory;
    }
}
