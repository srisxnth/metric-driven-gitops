package io.releasecontrol.rollout;

/**
 * Stable/candidate split derived from a single authoritative weight (T-06). Fixes the report's §7.8 defect,
 * where the overview showed 90/10 while the controller was at 50%: both labels now come from one value.
 */
public record TrafficSplit(int stablePercent, int canaryPercent, String source) {
    public TrafficSplit {
        if (canaryPercent < 0 || canaryPercent > 100) throw new IllegalArgumentException("canary weight out of range: " + canaryPercent);
        if (stablePercent + canaryPercent != 100) throw new IllegalArgumentException("split must sum to 100");
    }

    public static TrafficSplit fromCanaryWeight(int canaryWeight, String source) {
        int w = Math.max(0, Math.min(100, canaryWeight));
        return new TrafficSplit(100 - w, w, source);
    }
}
