package io.releasecontrol;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * GitOps Release Control Center (report §4.3). Hexagonal layout:
 * <ul>
 *   <li>domain: {@code analysis}, {@code rollout}, {@code dora} hold pure, unit-tested decision logic;</li>
 *   <li>ports: {@code RolloutGateway}, {@code GitOpsGateway}, {@code MetricsGateway};</li>
 *   <li>adapters: Kubernetes/Argo CD/Prometheus for real clusters, {@code simulation} for the local lab;</li>
 *   <li>application: {@code tracking} turns controller observations into DORA events; {@code api} exposes REST.</li>
 * </ul>
 */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class ReleaseControlCenterApplication {
    public static void main(String[] args) {
        SpringApplication.run(ReleaseControlCenterApplication.class, args);
    }
}
