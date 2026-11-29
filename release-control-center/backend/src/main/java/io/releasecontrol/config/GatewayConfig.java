package io.releasecontrol.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.fabric8.kubernetes.client.KubernetesClient;
import io.fabric8.kubernetes.client.KubernetesClientBuilder;
import io.releasecontrol.analysis.GatePolicy;
import io.releasecontrol.argocd.ArgoCdRestGateway;
import io.releasecontrol.argocd.GitOpsGateway;
import io.releasecontrol.metrics.CandidateHealthService;
import io.releasecontrol.rollout.KubernetesRolloutGateway;
import io.releasecontrol.rollout.RolloutGateway;
import io.releasecontrol.simulation.SimulatedController;
import io.releasecontrol.simulation.SyntheticTelemetry;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.context.event.EventListener;

import java.time.Clock;

/** Selects adapters for the configured mode: a real cluster, or the self-contained simulation lab. */
@Configuration
public class GatewayConfig {

    @Bean
    Clock clock() { return Clock.systemUTC(); }

    @Configuration
    @ConditionalOnProperty(prefix = "rcc", name = "mode", havingValue = "kubernetes")
    static class KubernetesMode {
        @Bean(destroyMethod = "close")
        KubernetesClient kubernetesClient() { return new KubernetesClientBuilder().build(); }

        @Bean
        RolloutGateway rolloutGateway(KubernetesClient client, RccProperties props) {
            return new KubernetesRolloutGateway(client, props);
        }

        @Bean
        GitOpsGateway gitOpsGateway(RccProperties props, ObjectMapper json) {
            return new ArgoCdRestGateway(props, json);
        }
    }

    @Configuration
    @ConditionalOnProperty(prefix = "rcc", name = "mode", havingValue = "simulation", matchIfMissing = true)
    static class SimulationMode {
        @Bean
        SimulatedController simulatedController(RccProperties props, GatePolicy policy, Clock clock) {
            return new SimulatedController(props, policy, clock);
        }

        @Bean
        SyntheticTelemetry syntheticTelemetry(Clock clock) { return new SyntheticTelemetry(clock); }

        @EventListener(ContextRefreshedEvent.class)
        void bind(ContextRefreshedEvent e) {
            e.getApplicationContext().getBean(SimulatedController.class)
                    .bind(e.getApplicationContext().getBean(CandidateHealthService.class));
        }
    }
}
