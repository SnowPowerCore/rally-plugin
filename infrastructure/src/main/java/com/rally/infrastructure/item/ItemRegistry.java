package com.rally.infrastructure.item;

import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;
import com.rally.core.RallyConstants;
import com.rally.infrastructure.item.meta.DamageableMetaApplier;
import com.rally.infrastructure.item.meta.ItemMetaApplier;
import com.rally.infrastructure.item.meta.LeatherArmorMetaApplier;
import com.rally.infrastructure.item.meta.SkullMetaApplier;
import com.rally.infrastructure.parse.ColorCodes;
import com.rally.infrastructure.parse.Locales;
import com.rally.infrastructure.parse.Materials;
import com.rally.infrastructure.storage.JsonStore;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.inject.Singleton;
import java.lang.reflect.Type;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Logger;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

/**
 * Loads item definitions from {@code items.json} and builds ItemStacks keyed by {@code
 * referenceId}. Builds are cached; callers receive a clone.
 */
@Singleton
public final class ItemRegistry {

    private static final Type LIST_TYPE = new TypeToken<List<ItemDefinition>>() {}.getType();

    private final Map<String, ItemStack> byReferenceId = new LinkedHashMap<>();

    /** Localized builds per referenceId per locale, filled on demand. */
    private final Map<String, Map<String, ItemStack>> localizedByReferenceId =
            new LinkedHashMap<>();

    private final Map<String, ItemDefinition> definitions = new LinkedHashMap<>();
    private final Map<String, ItemMetaApplier> metaAppliers;
    private final JsonStore json;
    private final Logger logger;
    private final Path itemsFile;

    @Inject
    public ItemRegistry(@Named("dataFolder") Path dataFolder, JsonStore json, Logger logger) {
        this(dataFolder.resolve(RallyConstants.ITEMS_FILE_NAME), json, logger, defaultAppliers());
    }

    public ItemRegistry(
            Path itemsFile,
            JsonStore json,
            Logger logger,
            Map<String, ItemMetaApplier> metaAppliers) {
        this.itemsFile = itemsFile;
        this.json = json;
        this.logger = logger;
        this.metaAppliers = new LinkedHashMap<>(metaAppliers);
        reload();
    }

    /** (Re)loads items from the configured items file. */
    public void reload() {
        loadFile(itemsFile);
    }

    public static Map<String, ItemMetaApplier> defaultAppliers() {
        Map<String, ItemMetaApplier> map = new LinkedHashMap<>();
        put(map, new DamageableMetaApplier());
        put(map, new SkullMetaApplier());
        put(map, new LeatherArmorMetaApplier());
        return map;
    }

    private static void put(Map<String, ItemMetaApplier> map, ItemMetaApplier applier) {
        map.put(applier.type(), applier);
    }

    /** (Re)loads items from the given file, replacing the current registry. */
    public void loadFile(Path itemsFile) {
        byReferenceId.clear();
        definitions.clear();
        List<ItemDefinition> loaded = json.loadOrDefault(itemsFile, LIST_TYPE, ArrayList::new);
        for (ItemDefinition def : loaded) {
            if (def.referenceId() == null || def.referenceId().isBlank()) {
                logger.warning("Item '" + def.id() + "' has no referenceId; skipped");
                continue;
            }
            Optional<ItemStack> built = build(def);
            if (built.isPresent()) {
                byReferenceId.put(def.referenceId(), built.get());
                definitions.put(def.referenceId(), def);
            }
        }
        logger.info("Loaded " + byReferenceId.size() + " items from items.json");
    }

    public Optional<ItemStack> create(String referenceId) {
        if (referenceId == null || referenceId.isBlank()) {
            return Optional.empty();
        }
        ItemStack cached = byReferenceId.get(referenceId.trim());
        return cached == null ? Optional.empty() : Optional.of(cached.clone());
    }

    /**
     * Locale-aware variant: name/lore/title overrides from the item's {@code nameLocales}/{@code
     * loreLocales} for the locale; English (the base fields) whenever the locale has no override.
     * Built lazily, cached per locale, clones handed out like everywhere else.
     */
    public Optional<ItemStack> create(String referenceId, String locale) {
        if (locale == null || locale.isBlank() || "en".equals(locale)) {
            return create(referenceId);
        }
        String ref = referenceId == null ? "" : referenceId.trim();
        if (ref.isBlank()) {
            return Optional.empty();
        }
        Map<String, ItemStack> byLocale =
                localizedByReferenceId.computeIfAbsent(ref, k -> new LinkedHashMap<>());
        ItemStack cached = byLocale.get(locale);
        if (cached != null) {
            return Optional.of(cached.clone());
        }
        ItemDefinition def = definitions.get(ref);
        if (def == null) {
            return Optional.empty();
        }
        String name = Locales.pick(def.nameLocales(), locale, def.name());
        List<String> lore = Locales.pickList(def.loreLocales(), locale, def.lore());
        Optional<ItemStack> built = build(def, name, lore);
        built.ifPresent(stack -> byLocale.put(locale, stack));
        return built.map(ItemStack::clone);
    }

    public Optional<ItemDefinition> definition(String referenceId) {
        return Optional.ofNullable(definitions.get(referenceId));
    }

    private Optional<ItemStack> build(ItemDefinition def) {
        return build(def, def.name(), def.lore());
    }

    private Optional<ItemStack> build(ItemDefinition def, String name, List<String> lore) {
        Optional<Material> material = Materials.material(def.material());
        if (material.isEmpty()) {
            logger.warning(
                    "Item '"
                            + def.referenceId()
                            + "' has unknown material '"
                            + def.material()
                            + "'");
            return Optional.empty();
        }

        ItemStack stack = new ItemStack(material.get(), Math.max(1, def.amount()));
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            logger.warning("Item '" + def.referenceId() + "' has no editable meta");
            return Optional.empty();
        }

        if (name != null && !name.isEmpty()) {
            meta.displayName(ColorCodes.component(name));
        }
        if (!lore.isEmpty()) {
            List<net.kyori.adventure.text.Component> loreComponents = new ArrayList<>();
            for (String line : lore) {
                loreComponents.add(ColorCodes.component(line));
            }
            meta.lore(loreComponents);
        }
        def.enchants()
                .forEach((enchantName, level) ->
                        Materials.enchant(enchantName)
                                .ifPresentOrElse(
                                        enchantment -> meta.addEnchant(enchantment, level, true),
                                        () ->
                                                logger.warning(
                                                        "Item '"
                                                                + def.referenceId()
                                                                + "': unknown enchant '"
                                                                + enchantName
                                                                + "'")));
        for (String flag : def.flags()) {
            try {
                meta.addItemFlags(ItemFlag.valueOf(flag.trim().toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException e) {
                logger.warning("Item '" + def.referenceId() + "': unknown flag '" + flag + "'");
            }
        }
        if (def.unbreakable() != null) {
            meta.setUnbreakable(def.unbreakable());
        }

        JsonObject metaBlock = def.meta();
        if (metaBlock != null && metaBlock.has("type")) {
            ItemMetaApplier applier = metaAppliers.get(metaBlock.get("type").getAsString());
            if (applier != null) {
                applier.apply(stack, meta, metaBlock);
            } else {
                logger.warning(
                        "Item '"
                                + def.referenceId()
                                + "': unknown meta type '"
                                + metaBlock.get("type").getAsString()
                                + "'");
            }
        }

        // Self-identification: marker items carry their referenceId in item PDC.
        meta.getPersistentDataContainer()
                .set(
                        RallyConstants.key(RallyConstants.ITEM_REFERENCE_PDC_KEY),
                        PersistentDataType.STRING,
                        def.referenceId());

        stack.setItemMeta(meta);

        JsonObject additional = def.additionalInfo();
        if (additional != null && additional.has("glow") && additional.get("glow").getAsBoolean()) {
            applyGlow(stack);
        }
        return Optional.of(stack);
    }

    private void applyGlow(ItemStack stack) {
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return;
        }
        meta.addEnchant(Enchantment.UNBREAKING, 1, true);
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        stack.setItemMeta(meta);
    }
}
