package com.rally.infrastructure.inv;

import java.util.ArrayList;
import java.util.List;

/**
 * One entry of the inventories JSON (omega-inv-holder compatible schema).
 */
public final class InventoryDefinition {

    private String id = "";
    private String type = "CHEST";
    private int size = 27;
    private String name = "";
    private Command command = null;
    private List<InvSlot> items = new ArrayList<>();

    public String id() {
        return id;
    }

    public String type() {
        return type;
    }

    public int size() {
        return size;
    }

    public String name() {
        return name;
    }

    public Command command() {
        return command;
    }

    public List<InvSlot> items() {
        return items;
    }

    /** Optional auto-open command: {@code {"name": ..., "permission": ...}}. */
    public static final class Command {

        private String name = "";
        private String permission = null;

        public String name() {
            return name;
        }

        public String permission() {
            return permission;
        }
    }
}
