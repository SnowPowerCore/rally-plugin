package com.rally.core.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * One crossing line inside a race: a kind, its order index (for checkpoints) and every marker block
 * that belongs to the line.
 */
public final class MarkerLine {

    private final MarkerKind kind;
    private final int index;
    private final List<BlockRef> blocks;

    public MarkerLine(MarkerKind kind, int index, List<BlockRef> blocks) {
        this.kind = Objects.requireNonNull(kind, "kind");
        this.index = index;
        this.blocks = blocks == null ? new ArrayList<>() : new ArrayList<>(blocks);
    }

    public MarkerKind kind() {
        return kind;
    }

    public int index() {
        return index;
    }

    public List<BlockRef> blocks() {
        return Collections.unmodifiableList(blocks);
    }

    public void addBlock(BlockRef block) {
        if (block != null && !blocks.contains(block)) {
            blocks.add(block);
        }
    }

    public boolean removeBlock(BlockRef block) {
        return blocks.remove(block);
    }

    public boolean isEmpty() {
        return blocks.isEmpty();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof MarkerLine other)) {
            return false;
        }
        return kind == other.kind && index == other.index && blocks.equals(other.blocks);
    }

    @Override
    public int hashCode() {
        return Objects.hash(kind, index);
    }
}
