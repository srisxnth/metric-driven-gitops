package io.releasecontrol.dora;

/** Terminal outcome of one deployment attempt. Each attempt has exactly one (REQ-D03, §4.5). */
public enum DeploymentStatus { SUCCEEDED, FAILED }
