package io.releasecontrol.analysis;

/**
 * Outcome of evaluating one gate. INCONCLUSIVE is the safe state for missing data (REQ-OP02):
 * it never counts as a pass and never permits promotion.
 */
public enum GateStatus { PASS, FAIL, INCONCLUSIVE }
