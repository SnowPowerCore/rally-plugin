package com.rally.plugin.ui.render;

import com.rally.core.TimeFormat;
import com.rally.core.model.RaceDefinition;
import com.rally.core.model.RunResult;
import com.rally.infrastructure.parse.ColorCodes;
import com.rally.infrastructure.storage.ResultsRepository;
import com.rally.plugin.runtime.Medals;
import com.rally.plugin.runtime.Messages.Localized;
import com.rally.plugin.ui.InventoryRenderer;
import com.rally.plugin.ui.RaceEditorHolder;
import com.rally.plugin.ui.UiComponents;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/** Results overview: medal-ranked runs plus registered racers without one. */
@Singleton
public final class StatsRenderer implements InventoryRenderer {

    public static final String INVENTORY_ID = "rally_stats";

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final UiComponents ui;
    private final com.rally.plugin.runtime.Messages messages;
    private final ResultsRepository results;

    @Inject
    public StatsRenderer(
            UiComponents ui,
            com.rally.plugin.runtime.Messages messages,
            ResultsRepository results) {
        this.ui = ui;
        this.messages = messages;
        this.results = results;
    }

    @Override
    public String inventoryId() {
        return INVENTORY_ID;
    }

    @Override
    public void render(
            Player player, Inventory inventory, RaceDefinition race, RaceEditorHolder holder) {
        var loc = messages.forPlayer(player);
        List<RunResult> sorted = new ArrayList<>(results.load(race.id()));
        sorted.sort(Comparator.comparingLong(RunResult::finishTimeMillis));

        List<ItemStack> cards = new ArrayList<>();
        int rank = 1;
        for (RunResult result : sorted) {
            cards.add(resultCard(loc, race, result, rank++));
        }
        for (var racer : race.racers()) {
            boolean hasResult = sorted.stream().anyMatch(r -> r.racerId().equals(racer.playerId()));
            if (!hasResult) {
                cards.add(noTimeCard(loc, racer));
            }
        }

        RacersRenderer.paginate(ui, loc, inventory, cards, holder);

        ItemStack info = ui.firstByReference(inventory, "rally:ui/stats_info");
        if (info != null) {
            ui.rename(
                    info,
                    loc.text(
                            "stats_info_label",
                            "{race}",
                            race.name(),
                            "{runs}",
                            String.valueOf(sorted.size()),
                            "{racers}",
                            String.valueOf(race.racers().size())));
        }
    }

    private ItemStack resultCard(Localized loc, RaceDefinition race, RunResult result, int rank) {
        ItemStack card = new ItemStack(Material.PLAYER_HEAD);
        String timeText = TimeFormat.format(result.finishTimeMillis());
        String dateText =
                java.time.Instant.ofEpochMilli(result.finishEpochMillis())
                        .atZone(ZoneId.systemDefault())
                        .toLocalDateTime()
                        .format(DATE_FORMAT);
        String medal = Medals.of(rank);
        card.editMeta(meta -> {
            if (meta instanceof org.bukkit.inventory.meta.SkullMeta skull) {
                skull.setOwningPlayer(Bukkit.getOfflinePlayer(result.racerId()));
            }
            meta.displayName(
                    ColorCodes.component(
                            loc.text(
                                    "stats_entry",
                                    "{medal}",
                                    medal,
                                    "{player}",
                                    result.racerName())));
            meta.lore(
                    List.of(
                            ColorCodes.component(loc.text("stats_time", "{time}", timeText)),
                            ColorCodes.component(
                                    loc.text(
                                            "stats_checkpoints",
                                            "{count}",
                                            String.valueOf(result.checkpointsPassed()),
                                            "{total}",
                                            String.valueOf(race.checkpointCount()))),
                            ColorCodes.component(loc.text("stats_date", "{date}", dateText))));
        });
        return card;
    }

    private ItemStack noTimeCard(Localized loc, com.rally.core.model.RacerEntry racer) {
        ItemStack card = new ItemStack(Material.PLAYER_HEAD);
        card.editMeta(meta -> {
            if (meta instanceof org.bukkit.inventory.meta.SkullMeta skull) {
                skull.setOwningPlayer(Bukkit.getOfflinePlayer(racer.playerId()));
            }
            meta.displayName(
                    ColorCodes.component(loc.text("stats_no_time", "{player}", racer.name())));
            meta.lore(List.of(ColorCodes.component(loc.text("stats_not_finished"))));
        });
        return card;
    }
}
