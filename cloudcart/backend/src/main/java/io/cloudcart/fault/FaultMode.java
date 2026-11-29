package io.cloudcart.fault;

/**
 * Controlled fault modes exposed by the experiment lab (report §5.3, Table 6.2, REQ-F07).
 */
public enum FaultMode {
    /** Baseline: no injected fault. */
    NORMAL("No injected fault", "All gates satisfied with sufficient samples"),
    /** Bounded 2.5 s delay on business API requests. */
    HIGH_LATENCY("Bounded 2.5 s request delay", "P95 exceeds 500 ms"),
    /** HTTP 500 on a stated share (default 50%) of business API requests. */
    HTTP_ERRORS("HTTP 500 on 50% of requests", "Candidate HTTP success falls below 98%"),
    /** Order transactions are forced to fail and roll back. */
    TRANSACTION_FAILURE("Force order transaction failures", "Transaction success falls below 97%"),
    /** Controlled computation spike on bounded worker threads. */
    CPU_STRESS("Controlled computation spike", "CPU usage rises; latency may change"),
    /** Controlled allocation of bounded heap buffers. */
    MEMORY_STRESS("Controlled allocation buffers", "Memory rises; possible errors/latency");

    private final String behaviour;
    private final String expectedMeasurement;

    FaultMode(String behaviour, String expectedMeasurement) {
        this.behaviour = behaviour;
        this.expectedMeasurement = expectedMeasurement;
    }

    public String behaviour() { return behaviour; }
    public String expectedMeasurement() { return expectedMeasurement; }
}
