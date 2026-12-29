package com.rally.infrastructure.item;

import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One entry of the items JSON (omega-item-loader compatible schema).
 */
public final class ItemDefinition {

    private String id = "";
    private String referenceId = "";
    private String material = "";
    private int amount = 1;
    private String name = null;
    private List<String> lore = new ArrayList<>();
    /** Optional localized name overrides, keyed by locale code ({@code ru}). */
    private Map<String, String> nameLocales = new LinkedHashMap<>();
    /** Optional localized lore overrides, keyed by locale code. */
    private Map<String, List<String>> loreLocales = new LinkedHashMap<>();
    private Map<String, Integer> enchants = new LinkedHashMap<>();
    private Boolean unbreakable = null;
    private List<String> flags = new ArrayList<>();
    private JsonObject additionalInfo = null;
    private JsonObject meta = null;

    public String id() {
        return id;
    }

    public String referenceId() {
        return referenceId;
    }

    public String material() {
        return material;
    }

    public int amount() {
        return amount;
    }

    public String name() {
        return name;
    }

    public Map<String, String> nameLocales() {
        return nameLocales;
    }

    public List<String> lore() {
        return lore;
    }

    public Map<String, List<String>> loreLocales() {
        return loreLocales;
    }

    public Map<String, Integer> enchants() {
        return enchants;
    }

    public Boolean unbreakable() {
        return unbreakable;
    }

    public List<String> flags() {
        return flags;
    }

    public JsonObject additionalInfo() {
        return additionalInfo;
    }

    public JsonObject meta() {
        return meta;
    }
}
