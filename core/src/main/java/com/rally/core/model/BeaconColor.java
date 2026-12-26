package com.rally.core.model;

/**
 * Beam color of the lit checkpoint / finish markers. The client-side beam
 * comes from a vanilla test instance block, whose color is derived from the
 * test status only: {@code cleared} renders no beam at all, {@code running}
 * renders gray (#808080), {@code finished} renders green (#00ff00) and
 * {@code finished} with an error marker renders red (#ff0000). These are
 * the only options the beam can produce. {@link #OFF} is the default.
 */
public enum BeaconColor {
    OFF("cleared"),
    GRAY("running"),
    GREEN("finished"),
    RED("finished");

    private final String statusId;

    BeaconColor(String statusId) {
        this.statusId = statusId;
    }

    /** Test instance status the client maps to this beam color. */
    public String statusId() {
        return statusId;
    }

    /** Red requires the error marker so the required-failed beam is chosen. */
    public boolean errorMarker() {
        return this == RED;
    }
}
