package com.rally.plugin.ui.action;

import com.rally.core.RallyConstants;
import com.rally.plugin.ui.RaceUiService;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.Optional;
import org.bukkit.persistence.PersistentDataType;

/** Generic navigation: opens the layout id carried in the item's PDC. */
@Singleton
public final class OpenInventoryAction implements EditorAction {

    private final RaceUiService ui;

    @Inject
    public OpenInventoryAction(RaceUiService ui) {
        this.ui = ui;
    }

    @Override
    public void execute(EditorActionContext context) {
        String layoutId =
                Optional.ofNullable(context.clicked().getItemMeta())
                        .map(meta ->
                                meta.getPersistentDataContainer()
                                        .get(
                                                RallyConstants.key(
                                                        RallyConstants.EDITOR_LAYOUT_PDC_KEY),
                                                PersistentDataType.STRING))
                        .orElse(null);
        if (layoutId != null) {
            ui.open(context.player(), layoutId, context.raceId(), 0);
        }
    }
}
