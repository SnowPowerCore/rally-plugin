package com.rally.plugin.runtime.place;

import com.rally.core.model.MarkerKind;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Optional;
import org.bukkit.Chunk;
import org.bukkit.block.Block;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

/**
 * Tagging and identification of placed marker blocks.
 *
 * <p>Identification of a placed block lives in its chunk PDC under {@code
 * rally:marker.<localX>_<y>_<localZ>} with value {@code base64url(raceId):base64url(kind):index}.
 * Marker items carry the same descriptor in item PDC under {@code rally:marker_item} so the
 * placement listener can tag the block it becomes.
 */
public final class MarkerCodec {

    public record MarkerDescriptor(String raceId, MarkerKind kind, int index) {}

    private MarkerCodec() {}

    public static void stampItem(ItemMeta meta, String raceId, MarkerKind kind, int index) {
        meta.getPersistentDataContainer()
                .set(
                        com.rally.core.RallyConstants.key("marker_item"),
                        PersistentDataType.STRING,
                        encode(raceId, kind, index));
    }

    public static Optional<MarkerDescriptor> fromItem(ItemStack stack) {
        if (stack == null) {
            return Optional.empty();
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return Optional.empty();
        }
        return fromItemMeta(meta);
    }

    public static Optional<MarkerDescriptor> fromItemMeta(ItemMeta meta) {
        String encoded =
                meta.getPersistentDataContainer()
                        .get(
                                com.rally.core.RallyConstants.key("marker_item"),
                                PersistentDataType.STRING);
        return encoded == null ? Optional.empty() : decode(encoded);
    }

    public static void tagBlock(Block block, MarkerDescriptor descriptor) {
        Chunk chunk = block.getChunk();
        chunk.getPersistentDataContainer()
                .set(
                        com.rally.core.RallyConstants.markerChunkKey(
                                block.getX() & 15, block.getY(), block.getZ() & 15),
                        PersistentDataType.STRING,
                        encode(descriptor.raceId(), descriptor.kind(), descriptor.index()));
    }

    public static Optional<MarkerDescriptor> fromBlock(Block block) {
        if (block == null) {
            return Optional.empty();
        }
        String encoded =
                block.getChunk()
                        .getPersistentDataContainer()
                        .get(
                                com.rally.core.RallyConstants.markerChunkKey(
                                        block.getX() & 15, block.getY(), block.getZ() & 15),
                                PersistentDataType.STRING);
        return encoded == null ? Optional.empty() : decode(encoded);
    }

    public static void clearBlock(Block block) {
        block.getChunk()
                .getPersistentDataContainer()
                .remove(
                        com.rally.core.RallyConstants.markerChunkKey(
                                block.getX() & 15, block.getY(), block.getZ() & 15));
    }

    /** {@code b64url(raceId):b64url(kind):index} — delimiter-safe encoding. */
    public static String encode(String raceId, MarkerKind kind, int index) {
        return b64url(raceId == null ? "" : raceId) + ":" + b64url(kind.name()) + ":" + index;
    }

    public static Optional<MarkerDescriptor> decode(String value) {
        String[] parts = value.split(":", 3);
        if (parts.length != 3) {
            return Optional.empty();
        }
        try {
            String raceId = unb64url(parts[0]);
            MarkerKind kind = MarkerKind.valueOf(unb64url(parts[1]));
            int index = Integer.parseInt(parts[2]);
            return Optional.of(new MarkerDescriptor(raceId, kind, index));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private static String b64url(String value) {
        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private static String unb64url(String value) {
        byte[] decoded = Base64.getUrlDecoder().decode(value);
        return new String(decoded, StandardCharsets.UTF_8);
    }
}
