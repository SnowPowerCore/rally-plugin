package com.rally.plugin.ui.action;

import com.rally.core.RallyConstants;
import com.rally.core.model.MarkerKind;
import com.rally.plugin.ui.RaceUiService;
import com.rally.plugin.ui.render.BlocksRenderer;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.Optional;
import org.bukkit.persistence.PersistentDataType;

/** Opens the block picker for the marker kind carried in the item's PDC. */
@Singleton
public final class OpenBlocksAction implements EditorAction {

    private final RaceUiService ui;

    @Inject
    public OpenBlocksAction(RaceUiService ui) {
        this.ui = ui;
    }

    @Override
    public void execute(EditorActionContext context) {
        String kind =
                Optional.ofNullable(context.clicked().getItemMeta())
                        .map(meta ->
                                meta.getPersistentDataContainer()
                                        .get(
                                                RallyConstants.key(
                                                        RallyConstants.BLOCK_KIND_PDC_KEY),
                                                PersistentDataType.STRING))
                        .orElse(MarkerKind.START.name());
        ui.open(context.player(), BlocksRenderer.INVENTORY_ID, context.raceId(), 0, kind);
    }
}
