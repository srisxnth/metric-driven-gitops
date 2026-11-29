package io.releasecontrol.simulation;

import io.releasecontrol.analysis.GatePolicy;
import io.releasecontrol.analysis.GateResult;
import io.releasecontrol.analysis.GateStatus;
import io.releasecontrol.argocd.ApplicationView;
import io.releasecontrol.argocd.GitOpsGateway;
import io.releasecontrol.config.RccProperties;
import io.releasecontrol.metrics.CandidateHealthService;
import io.releasecontrol.rollout.*;
import io.releasecontrol.tracking.ReleaseAnnotations;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/**
 * A faithful, in-process model of the Argo Rollouts canary controller for the local lab (docker compose)
 * and for demos without a cluster. It follows the same step list as argo-rollouts/rollout.yaml, the same
 * background-analysis semantics (failureLimit, inconclusive => pause) and evaluates the same candidate
 * gates, against real Prometheus metrics from the canary container when available.
 */
public class SimulatedController implements RolloutGateway, GitOpsGateway {
    private static final Logger log = LoggerFactory.getLogger(SimulatedController.class);
    static final List<Integer> WEIGHTS = List.of(10, 25, 50, 75, 100);
    /** setWeight/pause pairs: steps 0,2,4,6,8 are setWeight; 1,3,5,7 are pauses (mirrors rollout.yaml). */
    static final int TOTAL_STEPS = 9;
    static final String NAMESPACE = "default";
    static final String NAME = "cloudcart-backend";
    static final String IMAGE = "ghcr.io/srisxnth/cloudcart-backend";

    private final RccProperties.Simulation cfg;
    private final GatePolicy policy;
    private final Clock clock;
    private CandidateHealthService health;

    // controller state (guarded by this)
    private String stableTag;
    private String stableHash = "6d9f8c7b5";
    private String candidateTag;
    private String candidateHash;
    private int step;
    private boolean paused;
    private boolean aborted;
    private String message = "Rollout is healthy";
    private Instant stepEnteredAt;
    private Instant attemptStartedAt;
    private Instant completedAt;
    private Instant commitTime;
    private String commitSha;
    private int attempts;
    private int failures;
    private int inconclusive;
    private final Deque<AnalysisRunView.Measurement> measurements = new ArrayDeque<>();
    private final Deque<RolloutEventView> events = new ArrayDeque<>();

    public SimulatedController(RccProperties props, GatePolicy policy, Clock clock) {
        this.cfg = props.simulation();
        this.policy = policy;
        this.clock = clock;
        this.stableTag = cfg.stableTag();
        this.completedAt = clock.instant();
        event("Normal", "RolloutCompleted", "Stable revision " + stableTag + " serving 100% of traffic");
    }

    public void bind(CandidateHealthService health) { this.health = health; }

    // ---- RolloutGateway ------------------------------------------------------------------------------------

    @Override public String kind() { return "simulation"; }
    @Override public boolean reachable() { return true; }

    @Override
    public synchronized List<RolloutView> list() { return List.of(view()); }

    @Override
    public synchronized Optional<RolloutView> get(String namespace, String name) {
        return NAMESPACE.equals(namespace) && NAME.equals(name) ? Optional.of(view()) : Optional.empty();
    }

    @Override
    public String metricsHash(RolloutView v) {
        // Every simulated candidate is served by the canary container, whose series carry this hash label.
        return v.canaryInProgress() ? cfg.candidateHash() : "stable";
    }

    @Override
    public synchronized void apply(String namespace, String name, RolloutAction action) {
        switch (action) {
            case PAUSE -> { paused = true; message = "Paused by operator"; event("Normal", "RolloutPaused", message); }
            case RESUME -> { paused = false; message = "Resumed by operator"; event("Normal", "RolloutResumed", message); }
            case PROMOTE -> {
                paused = false;
                event("Normal", "RolloutPromoted", "Operator promoted past step " + step);
                advance();
            }
            case ABORT -> abort("Aborted by operator");
            case RETRY -> {
                aborted = false;
                failures = 0;
                inconclusive = 0;
                step = 0;
                stepEnteredAt = clock.instant();
                message = "Retrying candidate " + candidateTag;
                event("Normal", "RolloutRetried", message);
            }
        }
    }

    // ---- GitOpsGateway -------------------------------------------------------------------------------------

    @Override
    public synchronized List<ApplicationView> applications() {
        Instant now = clock.instant();
        String health = aborted ? "Degraded" : candidateHash != null ? "Progressing" : "Healthy";
        String rev = commitSha != null ? commitSha : "a82fc31e4b7d";
        return List.of(
                new ApplicationView("cloudcart", "capstone", "https://github.com/srisxnth/metric-driven-gitops.git",
                        "kubernetes/overlays/lab", "main", rev, "Synced", health, now),
                new ApplicationView("release-control-center", "capstone", "https://github.com/srisxnth/metric-driven-gitops.git",
                        "kubernetes/overlays/lab/release-control-center", "main", rev, "Synced", "Healthy", now),
                new ApplicationView("monitoring", "capstone", "https://github.com/srisxnth/metric-driven-gitops.git",
                        "monitoring", "main", rev, "Synced", "Healthy", now));
    }

    // ---- simulation control --------------------------------------------------------------------------------

    /** Starts a new candidate (the equivalent of Argo CD syncing a new image digest from Git). */
    public synchronized RolloutView startCandidate(String tag) {
        if (candidateHash != null && !aborted) throw new ActionRejectedException("A canary is already in progress");
        commitSha = randomHash() + "e4b7d";
        // The first candidate is the report's a82fc31; later ones are tagged with their short commit SHA.
        candidateTag = tag != null && !tag.isBlank() ? tag : attempts == 0 ? cfg.candidateTag() : commitSha.substring(0, 7);
        candidateHash = randomHash();
        attempts++;
        commitTime = clock.instant().minus(Duration.ofMinutes(20 + ThreadLocalRandom.current().nextInt(90)));
        step = 0;
        paused = false;
        aborted = false;
        failures = 0;
        inconclusive = 0;
        measurements.clear();
        attemptStartedAt = clock.instant();
        stepEnteredAt = attemptStartedAt;
        message = "Canary " + candidateTag + " started at 10%";
        event("Normal", "RolloutUpdated", "New revision " + candidateTag + " (" + candidateHash + ") from Git");
        return view();
    }

    @Scheduled(fixedDelayString = "${rcc.simulation.tick:PT2S}")
    public synchronized void tick() {
        Instant now = clock.instant();
        if (candidateHash == null) {
            if (cfg.autoStart() && completedAt != null && Duration.between(completedAt, now).compareTo(cfg.stepInterval().multipliedBy(2)) >= 0) {
                startCandidate(cfg.candidateTag());
            }
            return;
        }
        if (aborted || health == null) {
            if (aborted && cfg.autoStart() && Duration.between(stepEnteredAt, now).compareTo(cfg.stepInterval().multipliedBy(6)) >= 0) {
                // Lab hygiene: after a failed experiment, return to the stable baseline and try again later.
                event("Normal", "LabReset", "Failed candidate discarded; stable " + stableTag + " retained");
                candidateHash = null;
                candidateTag = null;
                aborted = false;
                completedAt = now;
                message = "Rollout is healthy";
            }
            return;
        }
        // Background analysis starts after the first setWeight (startingStep: 1 in rollout.yaml).
        CandidateHealthService.CandidateHealth h = health.evaluate(NAMESPACE, cfg.candidateHash());
        for (GateResult r : h.gates()) {
            measurements.addFirst(new AnalysisRunView.Measurement(r.gate().id(), r.status().name(),
                    r.reading() == null || r.reading().value() == null ? "no data" : String.valueOf(r.reading().value()), now));
        }
        while (measurements.size() > 30) measurements.removeLast();

        if (h.verdict() == GateStatus.FAIL) {
            failures++;
            if (failures > policy.failureLimit()) {
                String breached = h.gates().stream().filter(g -> g.status() == GateStatus.FAIL).map(GateResult::reason)
                        .reduce((a, b) -> a + "; " + b).orElse("gate breach");
                abort("Metric gate failed: " + breached);
            }
            return;
        }
        if (h.verdict() == GateStatus.INCONCLUSIVE) {
            inconclusive++;
            if (inconclusive > 3 && !paused) {
                paused = true;
                message = "Analysis inconclusive (insufficient or missing data): paused, no blind promotion";
                event("Warning", "AnalysisInconclusive", message);
            }
            return;
        }
        failures = 0;
        inconclusive = 0;
        if (!paused && Duration.between(stepEnteredAt, now).compareTo(cfg.stepInterval()) >= 0) advance();
    }

    private void advance() {
        // Jump to the next setWeight (skipping its pause), or complete.
        int next = step % 2 == 0 ? step + 2 : step + 1;
        if (next >= TOTAL_STEPS) {
            event("Normal", "RolloutCompleted", "Candidate " + candidateTag + " promoted to stable");
            stableTag = candidateTag;
            stableHash = candidateHash;
            candidateTag = null;
            candidateHash = null;
            step = TOTAL_STEPS;
            completedAt = clock.instant();
            message = "Rollout is healthy";
            return;
        }
        step = next;
        stepEnteredAt = clock.instant();
        int weight = WEIGHTS.get(step / 2);
        message = "Canary at " + weight + "%: analysis passing";
        event("Normal", "SetWeight", "Set canary weight to " + weight + "%");
    }

    private void abort(String reason) {
        aborted = true;
        paused = false;
        message = reason;
        stepEnteredAt = clock.instant();
        event("Warning", "RolloutAborted", reason + ". Traffic restored to stable " + stableTag);
        log.warn("Simulated rollout aborted: {}", reason);
    }

    private RolloutView view() {
        boolean inProgress = candidateHash != null;
        RolloutPhase phase = aborted ? RolloutPhase.ABORTED : !inProgress ? RolloutPhase.HEALTHY
                : paused ? RolloutPhase.PAUSED : RolloutPhase.PROGRESSING;
        int weight = !inProgress || aborted ? 0 : WEIGHTS.get(Math.min(step, TOTAL_STEPS - 1) / 2);
        List<Integer> weightSteps = List.of(0, 2, 4, 6, 8);
        Map<String, String> ann = new HashMap<>();
        ann.put(ReleaseAnnotations.VERSION, inProgress ? candidateTag : stableTag);
        if (commitSha != null) ann.put(ReleaseAnnotations.COMMIT_SHA, commitSha);
        if (commitTime != null) ann.put(ReleaseAnnotations.COMMIT_TIME, commitTime.toString());
        AnalysisRunView analysis = inProgress
                ? new AnalysisRunView(NAME + "-" + candidateHash + "-bg", aborted ? "Failed" : "Running", attemptStartedAt,
                message, List.copyOf(measurements))
                : null;
        return new RolloutView(NAMESPACE, NAME, phase, message,
                IMAGE + ":" + stableTag, IMAGE + ":" + (inProgress ? candidateTag : stableTag),
                stableHash, inProgress ? candidateHash : stableHash,
                inProgress ? step : TOTAL_STEPS, TOTAL_STEPS,
                Stages.derive(WEIGHTS, weightSteps, inProgress ? step : TOTAL_STEPS, inProgress, phase),
                TrafficSplit.fromCanaryWeight(weight, "simulated-controller"),
                null, analysis, List.copyOf(events), ann, clock.instant());
    }

    private void event(String type, String reason, String msg) {
        events.addFirst(new RolloutEventView(clock.instant(), type, reason, msg));
        while (events.size() > 50) events.removeLast();
    }

    private static String randomHash() {
        return String.format("%07x", ThreadLocalRandom.current().nextInt(0x1000000, 0xfffffff));
    }
}
