package io.cloudcart.config;

import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.boot.actuate.autoconfigure.metrics.MeterRegistryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Adds release labels to every series so analysis can be revision specific (report §2.5, R-04).
 * The pod-template hash label used by Argo Rollouts is attached by Prometheus relabelling.
 */
@Configuration
public class MetricsConfig {
    @Bean
    MeterRegistryCustomizer<MeterRegistry> releaseTags(ReleaseIdentity id) {
        return registry -> registry.config().commonTags(
                "application", "cloudcart-backend",
                "version", id.version(),
                "revision", id.revision(),
                "environment", id.environment());
    }
}
