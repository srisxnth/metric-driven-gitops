package io.releasecontrol.argocd;

import java.util.List;

/** Port to the GitOps reconciler (Argo CD). Read-only: the control center never writes desired state. */
public interface GitOpsGateway {
    List<ApplicationView> applications();

    boolean reachable();

    String kind();
}
