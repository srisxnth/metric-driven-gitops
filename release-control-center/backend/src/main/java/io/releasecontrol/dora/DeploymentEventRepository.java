package io.releasecontrol.dora;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface DeploymentEventRepository extends JpaRepository<DeploymentEvent, String> {
    List<DeploymentEvent> findByFinishedAtGreaterThanEqualAndFinishedAtBeforeOrderByFinishedAtAsc(Instant from, Instant to);

    List<DeploymentEvent> findTop20ByOrderByFinishedAtDesc();
}
