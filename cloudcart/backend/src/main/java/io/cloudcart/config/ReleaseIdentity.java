package io.cloudcart.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Release identity carried into every metric and audit record (REQ-D02, REQ-Q05).
 * Values are injected by the GitOps manifest through the Downward API, never hard-coded.
 */
@ConfigurationProperties(prefix = "cloudcart.release")
public record ReleaseIdentity(String version, String revision, String environment) {
    public ReleaseIdentity {
        version = blankTo(version, "dev");
        revision = blankTo(revision, "local");
        environment = blankTo(environment, "local");
    }

    private static String blankTo(String v, String d) {
        return v == null || v.isBlank() ? d : v;
    }
}
