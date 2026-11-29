package io.cloudcart.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Authorises privileged fault-lab actions (REQ-S01, T-19). The token is injected from a Kubernetes Secret
 * (REQ-S02) and compared in constant time. With no token configured, every write is rejected.
 */
@Component
public class OperatorTokenGuard {
    public static final String HEADER = "X-Operator-Token";
    public static final String ACTOR_HEADER = "X-Operator-Id";

    private final byte[] expected;

    public OperatorTokenGuard(@Value("${cloudcart.security.operator-token:}") String token) {
        this.expected = token == null || token.isBlank() ? null : token.getBytes(StandardCharsets.UTF_8);
    }

    public void check(String presented) {
        if (expected == null) throw new UnauthorizedException("Fault-lab writes are disabled: no operator token configured");
        if (presented == null || !MessageDigest.isEqual(expected, presented.getBytes(StandardCharsets.UTF_8))) {
            throw new UnauthorizedException("Missing or invalid " + HEADER);
        }
    }

    public boolean configured() { return expected != null; }
}
