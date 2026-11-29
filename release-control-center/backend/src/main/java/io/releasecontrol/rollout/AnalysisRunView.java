package io.releasecontrol.rollout;

import java.time.Instant;
import java.util.List;

public record AnalysisRunView(String name, String phase, Instant startedAt, String message, List<Measurement> measurements) {
    public record Measurement(String metric, String phase, String value, Instant finishedAt) {}
}
