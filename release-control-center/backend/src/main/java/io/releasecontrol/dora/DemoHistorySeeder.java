package io.releasecontrol.dora;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Random;

/**
 * Seeds eight weeks of deterministic, clearly-labelled history (source = "demo-seed") so the DORA trend is
 * meaningful in a fresh lab. Disabled by default; enabled only in the simulation profile.
 */
@Component
@ConditionalOnProperty(prefix = "rcc.dora", name = "seed-demo-history", havingValue = "true")
public class DemoHistorySeeder implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DemoHistorySeeder.class);
    private final DoraService dora;
    private final DeploymentEventRepository repo;
    private final Clock clock;

    public DemoHistorySeeder(DoraService dora, DeploymentEventRepository repo, Clock clock) {
        this.dora = dora;
        this.repo = repo;
        this.clock = clock;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (repo.count() > 0) return;
        Random rnd = new Random(20261128L); // fixed seed: reproducible demo data
        Instant now = clock.instant();
        int n = 0;
        for (int day = 56; day >= 1; day--) {
            int perDay = 2 + rnd.nextInt(4); // 2..5 deployments a day
            for (int k = 0; k < perDay; k++) {
                Instant finished = now.minus(Duration.ofDays(day)).plus(Duration.ofMinutes(60L + rnd.nextInt(600)));
                Instant commit = finished.minus(Duration.ofMinutes(40 + rnd.nextInt(140)));
                boolean failed = rnd.nextDouble() < 0.045;
                String id = "default/cloudcart-backend/seed-" + (n++);
                dora.record(new DeploymentEvent(id, "cloudcart-backend", "default", "v1." + (n / 20) + "." + (n % 20),
                        Integer.toHexString(rnd.nextInt()), "ghcr.io/srisxnth/cloudcart-backend:seed", commit,
                        finished.minus(Duration.ofMinutes(6)), finished,
                        failed ? DeploymentStatus.FAILED : DeploymentStatus.SUCCEEDED, "demo-seed"));
                if (failed) {
                    dora.recordRecovery(new RecoveryEvent(id, finished, finished.plus(Duration.ofSeconds(240 + rnd.nextInt(900))),
                            "Seeded: analysis gate breach"));
                }
            }
        }
        log.info("Seeded {} demo deployment events (source=demo-seed)", n);
    }
}
