package io.releasecontrol.tracking;

/**
 * Pod-template annotations written by the release workflow into the GitOps manifest. They carry release
 * identity from CI through Git to the controller (report §5.7 traceability chain).
 */
public final class ReleaseAnnotations {
    private ReleaseAnnotations() {}

    public static final String COMMIT_SHA = "release.gitops.io/commit-sha";
    public static final String COMMIT_TIME = "release.gitops.io/commit-time";
    public static final String VERSION = "release.gitops.io/version";
    public static final String WORKFLOW_RUN = "release.gitops.io/workflow-run";
}
