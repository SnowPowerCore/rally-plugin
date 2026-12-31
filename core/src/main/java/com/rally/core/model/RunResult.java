package com.rally.core.model;

import java.util.List;
import java.util.UUID;

/** A completed run, kept as a persistent result for the leaderboard. */
public record RunResult(
        UUID racerId,
        String racerName,
        long startEpochMillis,
        long finishEpochMillis,
        long finishTimeMillis,
        int checkpointsPassed,
        List<Long> checkpointEpochMillis) {}
