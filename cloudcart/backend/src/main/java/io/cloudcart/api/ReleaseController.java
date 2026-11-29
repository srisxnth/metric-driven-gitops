package io.cloudcart.api;

import io.cloudcart.config.ReleaseIdentity;
import io.cloudcart.fault.FaultController;
import io.cloudcart.fault.PodRole;
import io.cloudcart.fault.FaultLabProperties;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Lets a probe or operator confirm which revision actually served a request (REQ-F05, T-16). */
@RestController
public class ReleaseController {
    private final ReleaseIdentity release;
    private final FaultController faults;
    private final FaultLabProperties props;

    public ReleaseController(ReleaseIdentity release, FaultController faults, FaultLabProperties props) {
        this.release = release;
        this.faults = faults;
        this.props = props;
    }

    @GetMapping("/api/v1/release")
    public Map<String, Object> release() {
        return Map.of(
                "application", "cloudcart-backend",
                "version", release.version(),
                "revision", release.revision(),
                "environment", release.environment(),
                "podRole", PodRole.read(props.podLabelsFile()).orElse("unlabelled"),
                "faultMode", faults.effectiveMode().name());
    }
}
