package io.releasecontrol.rollout;

import java.time.Instant;

public record RolloutEventView(Instant at, String type, String reason, String message) {}
