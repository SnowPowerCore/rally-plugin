package com.rally.infrastructure.inv;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One entry of the inventories JSON (omega-inv-holder compatible schema).
 */
public final class InventoryDefinition {

    private String id = "";
    private String type = "CHEST";
    private int size = 27;
    private String name = "";
    /** Optional localized title overrides, keyed by locale code ({@code ru}). */
    private Map<String, String> titleLocales = new LinkedHashMap<>();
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

    /** Localized title overrides ({@code {race}}, {@code {stage}} still substituted). */
    public Map<String, String> titleLocales() {
        return titleLocales;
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
