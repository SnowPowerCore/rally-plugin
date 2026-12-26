package com.rally.core.model;

/**
 * Lifecycle stage of a race. Explicit transitions are performed by the
 * stage service (command or setup UI), with compensations on errors.
 */
public enum RaceStage {
    /** Being configured in the setup inventory; crossings are ignored. */
    SETUP,
    /** Configured and validated; waiting to be started. */
    READY,
    /** Actively accepting crossings from registered racers. */
    RUNNING,
    /** A racer lost connection mid-race: movement frozen, timing paused;
     * resumed via the owner or automatically when every racer is back. */
    PAUSED,
    /** Finished or stopped; crossings ignored, results kept. */
    ENDED
}
