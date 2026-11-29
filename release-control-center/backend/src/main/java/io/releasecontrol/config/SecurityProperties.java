package io.releasecontrol.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Credentials for the three roles (REQ-S01): VIEWER reads, OPERATOR acts on rollouts, INGEST lets CI post
 * deployment events. All passwords come from environment / Secrets (REQ-S02).
 */
@ConfigurationProperties(prefix = "rcc.security")
public record SecurityProperties(String viewerPassword, String operatorPassword, String ingestToken, String allowedOrigins) {}
