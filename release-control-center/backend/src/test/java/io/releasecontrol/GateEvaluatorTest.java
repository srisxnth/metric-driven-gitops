package io.releasecontrol;

import io.releasecontrol.analysis.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Boundary tests T-01..T-04 from report §6.2. */
class GateEvaluatorTest {
    private static final GatePolicy POLICY = new GatePolicy(null, null, null, null, null, null, null);
    private static final GateDefinition HTTP = POLICY.gates().get(0);
    private static final GateDefinition P95 = POLICY.gates().get(1);
    private static final GateDefinition TX = POLICY.gates().get(2);

    private static MetricReading r(Double v, long samples) {
        return new MetricReading(v, samples, "q", "2m", Instant.EPOCH);
    }

    @Test
    @DisplayName("T-01: HTTP success 98% passes and 97.99% fails")
    void t01() {
        assertThat(GateEvaluator.evaluate(HTTP, r(98.0, 500)).status()).isEqualTo(GateStatus.PASS);
        assertThat(GateEvaluator.evaluate(HTTP, r(97.99, 500)).status()).isEqualTo(GateStatus.FAIL);
    }

    @Test
    @DisplayName("T-02: P95 of 500 ms passes and 500.1 ms fails")
    void t02() {
        assertThat(GateEvaluator.evaluate(P95, r(500.0, 500)).status()).isEqualTo(GateStatus.PASS);
        assertThat(GateEvaluator.evaluate(P95, r(500.1, 500)).status()).isEqualTo(GateStatus.FAIL);
    }

    @Test
    @DisplayName("T-03: transaction success 97% passes and 96.99% fails")
    void t03() {
        assertThat(GateEvaluator.evaluate(TX, r(97.0, 100)).status()).isEqualTo(GateStatus.PASS);
        assertThat(GateEvaluator.evaluate(TX, r(96.99, 100)).status()).isEqualTo(GateStatus.FAIL);
    }

    @ParameterizedTest(name = "T-04: value {0} is never a blind pass")
    @ValueSource(doubles = {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY})
    void t04_nanIsInconclusive(double v) {
        assertThat(GateEvaluator.evaluate(HTTP, r(v, 500)).status()).isEqualTo(GateStatus.INCONCLUSIVE);
    }

    @Test
    @DisplayName("T-04: missing data and insufficient samples produce the safe INCONCLUSIVE state")
    void t04_missingAndLowSamples() {
        assertThat(GateEvaluator.evaluate(HTTP, null).status()).isEqualTo(GateStatus.INCONCLUSIVE);
        assertThat(GateEvaluator.evaluate(HTTP, MetricReading.noData("q", "2m", Instant.EPOCH)).status())
                .isEqualTo(GateStatus.INCONCLUSIVE);
        assertThat(GateEvaluator.evaluate(HTTP, r(100.0, 5)).status()).isEqualTo(GateStatus.INCONCLUSIVE);
        // A legitimate numeric zero with enough samples is a real (failing) measurement, not "no data".
        assertThat(GateEvaluator.evaluate(HTTP, r(0.0, 500)).status()).isEqualTo(GateStatus.FAIL);
    }

    @Test
    @DisplayName("Table 7.1: margins match the report (+1.8 pp, 355 ms, +2.5 pp)")
    void marginsMatchReport() {
        assertThat(GateEvaluator.evaluate(HTTP, r(99.8, 500)).margin()).isEqualTo(1.8);
        assertThat(GateEvaluator.evaluate(P95, r(145.0, 500)).margin()).isEqualTo(355.0);
        assertThat(GateEvaluator.evaluate(TX, r(99.5, 100)).margin()).isEqualTo(2.5);
    }

    @Test
    @DisplayName("Verdict: any FAIL fails; all PASS passes; otherwise INCONCLUSIVE")
    void verdict() {
        GateResult pass = GateEvaluator.evaluate(HTTP, r(99.0, 500));
        GateResult fail = GateEvaluator.evaluate(P95, r(900.0, 500));
        GateResult inc = GateEvaluator.evaluate(TX, null);
        assertThat(GateEvaluator.verdict(List.of(pass, pass))).isEqualTo(GateStatus.PASS);
        assertThat(GateEvaluator.verdict(List.of(pass, inc))).isEqualTo(GateStatus.INCONCLUSIVE);
        assertThat(GateEvaluator.verdict(List.of(pass, inc, fail))).isEqualTo(GateStatus.FAIL);
        assertThat(GateEvaluator.verdict(List.of())).isEqualTo(GateStatus.INCONCLUSIVE);
    }

    @Test
    @DisplayName("Candidate queries are revision specific (R-04) and exclude the fault-control API")
    void queriesAreCandidateSpecific() {
        String q = CandidateQueries.httpSuccessRatio("default", "a82fc31", "2m");
        assertThat(q).contains("rollouts_pod_template_hash=\"a82fc31\"").contains("status!~\"5..\"")
                .contains("uri!~\"/api/v1/(faults|release).*\"");
        assertThat(CandidateQueries.p95Seconds("default", "a82fc31", "2m")).startsWith("histogram_quantile(0.95");
    }
}
