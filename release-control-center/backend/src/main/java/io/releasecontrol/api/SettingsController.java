package io.releasecontrol.api;

import io.releasecontrol.analysis.GatePolicy;
import io.releasecontrol.audit.AuditEvent;
import io.releasecontrol.audit.AuditService;
import io.releasecontrol.config.RccProperties;
import org.springframework.boot.info.BuildProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Sanitised integration settings (E-UI-006). Tokens and passwords are never included. */
@RestController
public class SettingsController {
    private final RccProperties props;
    private final GatePolicy gates;
    private final AuditService audit;
    private final BuildProperties build;

    public SettingsController(RccProperties props, GatePolicy gates, AuditService audit, ObjectProvider<BuildProperties> build) {
        this.props = props;
        this.gates = gates;
        this.audit = audit;
        this.build = build.getIfAvailable();
    }

    public record Settings(String mode, String clusterLabel, String gitopsRepository, String gitopsPath,
                           String argoCdUrl, boolean argoCdTokenConfigured, String prometheusUrl, String cloudCartUrl,
                           List<String> namespaces, GatePolicy gates, String version, String stack) {}

    @GetMapping("/api/v1/settings")
    public Settings settings() {
        return new Settings(props.mode().name(), props.clusterLabel(), props.gitopsRepository(), props.gitopsPath(),
                props.argocd().url(), props.argocd().token() != null && !props.argocd().token().isBlank(),
                props.prometheus().url(), props.cloudcart().url(), props.kubernetes().namespaces(), gates,
                build == null ? "dev" : build.getVersion(), "Spring Boot 3.2 + React 18");
    }

    @GetMapping("/api/v1/audit")
    public List<AuditEvent> audit() { return audit.recent(); }
}
