package com.rally.plugin.ui.action;

import com.google.inject.Injector;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.Optional;
import java.util.logging.Logger;

/**
 * Resolves editor actions by name (omega-interactable's ActionFactory pattern): a bare snake_case
 * name like {@code give_marker} maps to {@code com.rally.plugin.ui.action.GiveMarkerAction}; a
 * fully-qualified name is allowed for extension. Instances come from the injector, so action
 * constructors receive their dependencies.
 */
@Singleton
public final class EditorActionFactory {

    private static final String DEFAULT_PACKAGE = "com.rally.plugin.ui.action.";

    private final Injector injector;
    private final ClassLoader classLoader;
    private final Logger logger;

    @Inject
    public EditorActionFactory(Injector injector, ClassLoader classLoader, Logger logger) {
        this.injector = injector;
        this.classLoader = classLoader;
        this.logger = logger;
    }

    public Optional<EditorAction> create(String typeName) {
        if (typeName == null || typeName.isBlank()) {
            return Optional.empty();
        }
        String fqcn =
                typeName.contains(".")
                        ? typeName
                        : DEFAULT_PACKAGE + pascalCase(typeName) + "Action";

        try {
            Class<?> cls = Class.forName(fqcn, true, classLoader);
            if (!EditorAction.class.isAssignableFrom(cls)) {
                logger.warning("Editor action does not implement EditorAction: " + fqcn);
                return Optional.empty();
            }
            @SuppressWarnings("unchecked")
            Class<? extends EditorAction> actionClass = (Class<? extends EditorAction>) cls;
            return Optional.of(injector.getInstance(actionClass));
        } catch (ClassNotFoundException e) {
            logger.warning("Unknown editor action: " + typeName);
            return Optional.empty();
        } catch (Exception e) {
            logger.warning("Failed to construct editor action " + typeName + ": " + e.getMessage());
            return Optional.empty();
        }
    }

    /** {@code num_plus_10} → {@code NumPlus10}. */
    private static String pascalCase(String snake) {
        StringBuilder out = new StringBuilder();
        for (String part : snake.split("_")) {
            if (!part.isEmpty()) {
                out.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
            }
        }
        return out.toString();
    }
}
