package com.rally.core.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * A configured race. Identity is the immutable {@link #id} (slug); the display name may be renamed.
 * Marker lines are grouped by kind; checkpoint lines are ordered by their index.
 */
public final class RaceDefinition {

    private final String id;
    private String name;
    private boolean leaderboardEnabled;
    private final List<MarkerLine> markers;

    /** Allowed EntityType names (uppercase); empty = on foot and any mount. */
    private final List<String> vehicles;

    /** When true, a run is cancelled if the racer dismounts mid-race. */
    private boolean cancelOnDismount;

    private RaceStage stage = RaceStage.SETUP;

    /** Number of ordered checkpoints (checkpoint marker lines 0..count-1). */
    private int checkpointCount = 0;

    /** Vertical capture tolerance in blocks; 0 = step exactly on the marker. */
    private int captureAreaY = 0;

    private final List<RacerEntry> racers = new ArrayList<>();

    /** Configured block material per marker kind (Material enum names). */
    private final Map<String, String> markerMaterials = new LinkedHashMap<>();

    /** Beam color of the lit checkpoint/finish markers; see {@link BeaconColor}. */
    private BeaconColor beaconColor = BeaconColor.OFF;

    /** Whether a racer may start a run while another run is still active. */
    private boolean concurrentRuns = true;

    /** Creator of the race; null on legacy races (manageable by anyone). */
    private UUID ownerUuid;

    /** Display name of {@link #ownerUuid} at creation time. */
    private String ownerName;

    public RaceDefinition(String id, String name) {
        this.id = id;
        this.name = name;
        this.leaderboardEnabled = false;
        this.markers = new ArrayList<>();
        this.vehicles = new ArrayList<>();
        this.cancelOnDismount = false;
    }

    public RaceStage stage() {
        return stage;
    }

    public void setStage(RaceStage stage) {
        this.stage = stage == null ? RaceStage.SETUP : stage;
    }

    public int checkpointCount() {
        return checkpointCount;
    }

    public void setCheckpointCount(int checkpointCount) {
        this.checkpointCount = Math.max(0, checkpointCount);
    }

    public int captureAreaY() {
        return captureAreaY;
    }

    public void setCaptureAreaY(int captureAreaY) {
        this.captureAreaY = Math.max(0, captureAreaY);
    }

    public List<RacerEntry> racers() {
        return Collections.unmodifiableList(racers);
    }

    /** Marker block material for the kind; kind-specific default when unset. */
    public String markerMaterial(MarkerKind kind) {
        String configured = markerMaterials.get(kind.name());
        if (configured != null && !configured.isBlank()) {
            return configured;
        }
        return switch (kind) {
            case START -> "LIME_WOOL";
            case FINISH -> "RED_WOOL";
            case CHECKPOINT -> "LIGHT_BLUE_WOOL";
        };
    }

    public void setMarkerMaterial(MarkerKind kind, String materialName) {
        if (materialName == null || materialName.isBlank()) {
            markerMaterials.remove(kind.name());
        } else {
            markerMaterials.put(
                    kind.name(), materialName.trim().toUpperCase(java.util.Locale.ROOT));
        }
    }

    public BeaconColor beaconColor() {
        return beaconColor == null ? BeaconColor.OFF : beaconColor;
    }

    public void setBeaconColor(BeaconColor beaconColor) {
        this.beaconColor = beaconColor == null ? BeaconColor.OFF : beaconColor;
    }

    public boolean allowsConcurrentRuns() {
        return concurrentRuns;
    }

    public void setConcurrentRuns(boolean concurrentRuns) {
        this.concurrentRuns = concurrentRuns;
    }

    /** Registers the creator as the race owner (immutable afterwards). */
    public void setOwner(UUID ownerId, String ownerDisplayName) {
        this.ownerUuid = ownerId;
        this.ownerName = ownerDisplayName;
    }

    public UUID ownerUuid() {
        return ownerUuid;
    }

    /** Display name of the owner, or {@code null} for legacy races. */
    public String ownerName() {
        return ownerName;
    }

    /**
     * Ownership rule: races without an owner (created before ownership existed, or by console) can
     * be managed by anyone; owned races only by their owner. Console always passes.
     */
    public boolean isManageableBy(UUID playerId, boolean console) {
        return console || ownerUuid == null || ownerUuid.equals(playerId);
    }

    public boolean addRacer(RacerEntry racer) {
        if (racer == null || racers.stream().anyMatch(r -> r.playerId().equals(racer.playerId()))) {
            return false;
        }
        racers.add(racer);
        return true;
    }

    public boolean removeRacer(UUID playerId) {
        return racers.removeIf(r -> r.playerId().equals(playerId));
    }

    public boolean isRacer(UUID playerId) {
        return racers.stream().anyMatch(r -> r.playerId().equals(playerId));
    }

    public void clearRacers() {
        racers.clear();
    }

    /** True when the race has start + finish lines and at least one racer. */
    public boolean hasStartAndFinish() {
        return startLine().map(line -> !line.isEmpty()).orElse(false)
                && finishLine().map(line -> !line.isEmpty()).orElse(false);
    }

    public List<String> vehicles() {
        return Collections.unmodifiableList(vehicles);
    }

    public boolean isFootAllowed() {
        return vehicles.isEmpty();
    }

    public boolean allowsAnyVehicle() {
        return vehicles.isEmpty();
    }

    public boolean allowsVehicle(org.bukkit.entity.EntityType type) {
        return vehicles.isEmpty() || (type != null && vehicles.contains(type.name()));
    }

    public boolean addVehicle(String typeName) {
        String name = typeName == null ? "" : typeName.trim().toUpperCase(java.util.Locale.ROOT);
        int colon = name.indexOf(':');
        if (colon >= 0) {
            name = name.substring(colon + 1);
        }
        if (name.isEmpty() || vehicles.contains(name)) {
            return false;
        }
        vehicles.add(name);
        return true;
    }

    public boolean removeVehicle(String typeName) {
        String name = typeName == null ? "" : typeName.trim().toUpperCase(java.util.Locale.ROOT);
        return vehicles.remove(name);
    }

    public void clearVehicles() {
        vehicles.clear();
    }

    public boolean isCancelOnDismount() {
        return cancelOnDismount;
    }

    public void setCancelOnDismount(boolean cancelOnDismount) {
        this.cancelOnDismount = cancelOnDismount;
    }

    public String id() {
        return id;
    }

    public String name() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public boolean isLeaderboardEnabled() {
        return leaderboardEnabled;
    }

    public void setLeaderboardEnabled(boolean leaderboardEnabled) {
        this.leaderboardEnabled = leaderboardEnabled;
    }

    public List<MarkerLine> markers() {
        return Collections.unmodifiableList(markers);
    }

    public Optional<MarkerLine> line(MarkerKind kind, int index) {
        return markers.stream()
                .filter(line -> line.kind() == kind && line.index() == index)
                .findFirst();
    }

    public MarkerLine ensureLine(MarkerKind kind, int index) {
        return line(kind, index)
                .orElseGet(() -> {
                    MarkerLine created = new MarkerLine(kind, index, new ArrayList<>());
                    markers.add(created);
                    sortMarkers();
                    return created;
                });
    }

    public Optional<MarkerLine> startLine() {
        return line(MarkerKind.START, 0);
    }

    public Optional<MarkerLine> finishLine() {
        return line(MarkerKind.FINISH, 0);
    }

    /** Checkpoint lines ordered by index, empty lines excluded. */
    public List<MarkerLine> checkpointLines() {
        return markers.stream()
                .filter(line -> line.kind() == MarkerKind.CHECKPOINT && !line.isEmpty())
                .sorted(Comparator.comparingInt(MarkerLine::index))
                .toList();
    }

    /** Checkpoint marker lines within the configured count, ordered by index. */
    public List<MarkerLine> activeCheckpointLines() {
        return checkpointLines().stream().filter(line -> line.index() < checkpointCount).toList();
    }

    public String world() {
        return markers.stream()
                .flatMap(line -> line.blocks().stream())
                .map(BlockRef::world)
                .findFirst()
                .orElse(null);
    }

    private void sortMarkers() {
        markers.sort(Comparator.comparing(MarkerLine::kind).thenComparingInt(MarkerLine::index));
    }
}
