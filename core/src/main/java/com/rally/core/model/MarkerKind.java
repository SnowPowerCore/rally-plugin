package com.rally.core.model;

/**
 * Kind of a placed marker block. All markers of the same kind and index form
 * one line that must be crossed; checkpoint markers are order-sensitive by
 * their index (0, 1, 2, ...).
 */
public enum MarkerKind {
    START,
    FINISH,
    CHECKPOINT
}

