package io.releasecontrol.rollout;

/** Argo Rollouts phases (status.phase), plus ABORTED which the controller signals via status.abort. */
public enum RolloutPhase {
    HEALTHY, PROGRESSING, PAUSED, DEGRADED, ABORTED, UNKNOWN;

    public static RolloutPhase parse(String phase, boolean aborted) {
        if (aborted) return ABORTED;
        if (phase == null) return UNKNOWN;
        return switch (phase.toLowerCase()) {
            case "healthy" -> HEALTHY;
            case "progressing" -> PROGRESSING;
            case "paused" -> PAUSED;
            case "degraded" -> DEGRADED;
            default -> UNKNOWN;
        };
    }

    public boolean terminal() { return this == HEALTHY || this == ABORTED || this == DEGRADED; }
}
