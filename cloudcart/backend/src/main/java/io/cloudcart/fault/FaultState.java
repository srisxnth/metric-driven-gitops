package io.cloudcart.fault;

import java.time.Instant;

/** Immutable snapshot of the active fault, returned by the fault-control API. */
public record FaultState(
        FaultMode mode,
        Instant activatedAt,
        Instant expiresAt,
        String activatedBy,
        boolean labEnabled,
        boolean injectionPermitted,
        String podRole,
        String scope) {
}
