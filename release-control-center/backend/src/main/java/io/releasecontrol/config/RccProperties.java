package io.releasecontrol.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.List;

/**
 * Integration configuration (report §3.5, Settings screen E-UI-006). Secrets are only ever read from
 * the environment / Kubernetes Secrets (REQ-S02) and are never returned by the settings API.
 */
@ConfigurationProperties(prefix = "rcc")
public record RccProperties(
        Mode mode,
        String clusterLabel,
        String gitopsRepository,
        String gitopsPath,
        Kubernetes kubernetes,
        ArgoCd argocd,
        Prometheus prometheus,
        CloudCart cloudcart,
        Simulation simulation,
        Dora dora) {

    public enum Mode { KUBERNETES, SIMULATION }

    public RccProperties {
        mode = mode == null ? Mode.SIMULATION : mode;
        clusterLabel = clusterLabel == null ? "kind-gitops-lab" : clusterLabel;
        gitopsRepository = gitopsRepository == null ? "srisxnth/metric-driven-gitops" : gitopsRepository;
        gitopsPath = gitopsPath == null ? "kubernetes/overlays/lab" : gitopsPath;
        kubernetes = kubernetes == null ? new Kubernetes(null) : kubernetes;
        argocd = argocd == null ? new ArgoCd(null, null) : argocd;
        prometheus = prometheus == null ? new Prometheus(null, null) : prometheus;
        cloudcart = cloudcart == null ? new CloudCart(null) : cloudcart;
        simulation = simulation == null ? new Simulation(null, null, null, null, null) : simulation;
        dora = dora == null ? new Dora(false, null) : dora;
    }

    public record Kubernetes(List<String> namespaces) {
        public Kubernetes { namespaces = namespaces == null || namespaces.isEmpty() ? List.of("default") : namespaces; }
    }

    public record ArgoCd(String url, String token) {
        public ArgoCd { url = url == null ? "http://localhost:8080" : url; }
    }

    public record Prometheus(String url, Duration timeout) {
        public Prometheus {
            url = url == null ? "http://localhost:9090" : url;
            timeout = timeout == null ? Duration.ofSeconds(5) : timeout;
        }
    }

    public record CloudCart(String url) {
        public CloudCart { url = url == null ? "http://localhost:8081" : url; }
    }

    /**
     * Local lab without a cluster: a simulated Argo Rollouts controller that still evaluates the real
     * candidate metrics from Prometheus when available.
     */
    public record Simulation(Duration stepInterval, String stableTag, String candidateTag, String candidateHash,
                             Boolean autoStart) {
        public Simulation {
            stepInterval = stepInterval == null ? Duration.ofSeconds(30) : stepInterval;
            stableTag = stableTag == null ? "v1.2.0" : stableTag;
            candidateTag = candidateTag == null ? "a82fc31" : candidateTag;
            candidateHash = candidateHash == null ? "a82fc31" : candidateHash;
            autoStart = autoStart == null || autoStart;
        }
    }

    public record Dora(boolean seedDemoHistory, Integer defaultWindowDays) {
        public Dora { defaultWindowDays = defaultWindowDays == null ? 7 : defaultWindowDays; }
    }
}
