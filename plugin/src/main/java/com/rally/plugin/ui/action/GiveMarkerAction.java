package com.rally.plugin.ui.action;

import com.rally.core.model.MarkerKind;
import com.rally.core.model.RaceDefinition;
import com.rally.plugin.runtime.Messages;
import com.rally.plugin.runtime.RaceManager;
import com.rally.plugin.runtime.place.MarkerCodec;
import com.rally.plugin.ui.UiComponents;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.Optional;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/** Hands out a race-stamped marker block item. */
@Singleton
public final class GiveMarkerAction implements EditorAction {

    private final RaceManager races;
    private final UiComponents uiComponents;
    private final Messages messages;

    @Inject
    public GiveMarkerAction(RaceManager races, UiComponents uiComponents, Messages messages) {
        this.races = races;
        this.uiComponents = uiComponents;
        this.messages = messages;
    }

    @Override
    public void execute(EditorActionContext context) {
        Optional<MarkerCodec.MarkerDescriptor> template = MarkerCodec.fromItem(context.clicked());
        if (template.isEmpty()) {
            return;
        }
        MarkerKind kind = template.get().kind();
        int index = template.get().index();

        RaceDefinition race = races.get(context.raceId()).orElse(null);
        if (race == null) {
            return;
        }
        Material material =
                com.rally.infrastructure.parse.Materials.material(race.markerMaterial(kind))
                        .orElse(null);
        if (material == null) {
            return;
        }

        var loc = messages.forPlayer(context.player());
        String label = uiComponents.markerLabel(loc, kind, index);
        ItemStack stamped = new ItemStack(material);
        stamped.editMeta(meta -> {
            meta.displayName(com.rally.infrastructure.parse.ColorCodes.component(label));
            MarkerCodec.stampItem(meta, race.id(), kind, index);
        });
        context.player().getInventory().addItem(stamped);
        context.player()
                .sendMessage(
                        loc.format(
                                "marker_given",
                                "{item}",
                                label,
                                "{kind}",
                                loc.kind(kind),
                                "{race}",
                                race.name()));
    }
}
