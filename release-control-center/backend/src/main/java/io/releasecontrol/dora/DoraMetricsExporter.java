package io.releasecontrol.dora;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicReference;

/** Publishes the 7-day DORA values as Prometheus gauges for the Grafana delivery dashboard. NaN = no data. */
@Component
public class DoraMetricsExporter {
    private final DoraService dora;
    private final AtomicReference<DoraReport> last = new AtomicReference<>();

    public DoraMetricsExporter(DoraService dora, MeterRegistry registry) {
        this.dora = dora;
        gauge(registry, "dora.deployment.frequency.per.day", r -> r.deploymentFrequencyPerDay());
        gauge(registry, "dora.lead.time.median.hours", r -> r.leadTimeMedianHours());
        gauge(registry, "dora.change.failure.rate.percent", r -> r.changeFailureRatePercent());
        gauge(registry, "dora.time.to.recovery.mean.minutes", r -> r.meanTimeToRecoveryMinutes());
        gauge(registry, "dora.deployments.total", r -> (double) r.deployments());
    }

    private void gauge(MeterRegistry reg, String name, java.util.function.Function<DoraReport, Double> f) {
        Gauge.builder(name, last, ref -> {
            DoraReport r = ref.get();
            Double v = r == null ? null : f.apply(r);
            return v == null ? Double.NaN : v;
        }).tag("window", "7d").register(reg);
    }

    @Scheduled(fixedDelay = 30_000, initialDelay = 3_000)
    public void refresh() { last.set(dora.report(7)); }
}
