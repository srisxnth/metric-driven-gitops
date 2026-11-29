package io.releasecontrol.api;

import io.releasecontrol.argocd.ApplicationView;
import io.releasecontrol.argocd.GitOpsGateway;
import io.releasecontrol.config.RccProperties;
import io.releasecontrol.dora.DoraReport;
import io.releasecontrol.dora.DoraService;
import io.releasecontrol.metrics.MetricsGateway;
import io.releasecontrol.rollout.RolloutGateway;
import io.releasecontrol.rollout.RolloutPhase;
import io.releasecontrol.rollout.RolloutService;
import io.releasecontrol.security.Actor;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * One consolidated operator view (report §7.2). Every count is derived from the same controller snapshot and
 * the same DORA window, which removes the §7.8 inconsistencies (650% CFR, 90/10 labels at 50%).
 */
@RestController
public class OverviewController {
    private final RolloutService rollouts;
    private final GitOpsGateway gitops;
    private final MetricsGateway metrics;
    private final RolloutGateway rolloutGateway;
    private final DoraService dora;
    private final RccProperties props;

    public OverviewController(RolloutService rollouts, GitOpsGateway gitops, MetricsGateway metrics,
                              RolloutGateway rolloutGateway, DoraService dora, RccProperties props) {
        this.rollouts = rollouts;
        this.gitops = gitops;
        this.metrics = metrics;
        this.rolloutGateway = rolloutGateway;
        this.dora = dora;
        this.props = props;
    }

    public record Connectivity(boolean rolloutController, boolean gitops, boolean prometheus, String mode) {}

    public record Overview(int managedApplications, int healthyApplications, int activeRollouts, int abortedRollouts,
                           List<ApplicationView> applications, List<RolloutService.RolloutDetail> rollouts,
                           DoraReport dora, Connectivity connectivity, String clusterLabel) {}

    @GetMapping("/api/v1/overview")
    public Overview overview() {
        List<ApplicationView> apps = gitops.applications();
        List<RolloutService.RolloutDetail> details = rollouts.list().stream().map(rollouts::toDetail).toList();
        int active = (int) details.stream().filter(d -> d.rollout().canaryInProgress()
                && d.rollout().phase() != RolloutPhase.ABORTED).count();
        int aborted = (int) details.stream().filter(d -> d.rollout().phase() == RolloutPhase.ABORTED
                || d.rollout().phase() == RolloutPhase.DEGRADED).count();
        return new Overview(apps.size(), (int) apps.stream().filter(ApplicationView::healthy).count(), active, aborted,
                apps, details, dora.report(props.dora().defaultWindowDays()),
                new Connectivity(rolloutGateway.reachable(), gitops.reachable(), metrics.reachable(), props.mode().name()),
                props.clusterLabel());
    }

    public record Me(String username, List<String> roles) {}

    @GetMapping("/api/v1/me")
    public Me me() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        return new Me(Actor.current(), auth.getAuthorities().stream().map(GrantedAuthority::getAuthority)
                .map(a -> a.replace("ROLE_", "")).toList());
    }
}
