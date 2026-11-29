package io.cloudcart.fault;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/**
 * Reads this pod's Argo Rollouts role label (canary/stable) from the Downward API labels file.
 * The file is refreshed by the kubelet when Argo Rollouts relabels the pod after promotion.
 */
public final class PodRole {
    private PodRole() {}

    public static Optional<String> read(String labelsFile) {
        Path path = Path.of(labelsFile);
        if (!Files.isReadable(path)) return Optional.empty();
        try {
            return Files.readAllLines(path).stream()
                    .map(String::trim)
                    .filter(l -> l.startsWith("role="))
                    .map(l -> l.substring("role=".length()).replace("\"", ""))
                    .findFirst();
        } catch (IOException e) {
            return Optional.empty();
        }
    }
}
