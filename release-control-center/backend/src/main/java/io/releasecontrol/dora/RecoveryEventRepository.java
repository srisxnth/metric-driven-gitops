package io.releasecontrol.dora;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface RecoveryEventRepository extends JpaRepository<RecoveryEvent, String> {
    List<RecoveryEvent> findByDetectedAtGreaterThanEqualAndDetectedAtBefore(Instant from, Instant to);

    List<RecoveryEvent> findByRestoredAtIsNull();
}
