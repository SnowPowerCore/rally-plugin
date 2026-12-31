package com.rally.plugin.ui.action;

import com.rally.core.RallyConstants;
import com.rally.core.model.MarkerKind;
import com.rally.plugin.runtime.Messages;
import com.rally.plugin.runtime.RaceManager;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.Optional;
import org.bukkit.persistence.PersistentDataType;

/** Applies a picked block material to the marker kind it was picked for. */
@Singleton
public final class PickBlockAction implements EditorAction {

    private final RaceManager races;
    private final Messages messages;

    @Inject
    public PickBlockAction(RaceManager races, Messages messages) {
        this.races = races;
        this.messages = messages;
    }

    @Override
    public void execute(EditorActionContext context) {
        String kindRaw = pdc(context, RallyConstants.BLOCK_KIND_PDC_KEY).orElse(null);
        String materialRaw = pdc(context, RallyConstants.BLOCK_MATERIAL_PDC_KEY).orElse(null);
        if (kindRaw == null || materialRaw == null) {
            return;
        }
        MarkerKind kind;
        try {
            kind = MarkerKind.valueOf(kindRaw);
        } catch (IllegalArgumentException e) {
            return;
        }
        races.get(context.raceId())
                .ifPresent(race -> {
                    race.setMarkerMaterial(kind, materialRaw);
                    races.save(race);
                    var loc = messages.forPlayer(context.player());
                    context.player()
                            .sendMessage(
                                    loc.format(
                                            "block_selected",
                                            "{material}",
                                            materialRaw,
                                            "{kind}",
                                            loc.kind(kind)));
                });
    }

    private Optional<String> pdc(EditorActionContext context, String key) {
        return Optional.ofNullable(context.clicked().getItemMeta())
                .map(meta ->
                        meta.getPersistentDataContainer()
                                .get(RallyConstants.key(key), PersistentDataType.STRING));
    }
}
