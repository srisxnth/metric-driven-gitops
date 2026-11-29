package io.releasecontrol.argocd;

import java.time.Instant;

/**
 * Argo CD application state (REQ-F04): desired revision from Git versus observed sync and health.
 * Distinguishes a change in desired state from a confirmed change in running state (report §3.1).
 */
public record ApplicationView(String name, String project, String repoUrl, String path, String targetRevision,
                              String syncedRevision, String syncStatus, String healthStatus, Instant reconciledAt) {
    public boolean healthy() { return "Healthy".equalsIgnoreCase(healthStatus); }
    public boolean synced() { return "Synced".equalsIgnoreCase(syncStatus); }
}
