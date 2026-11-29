package io.cloudcart.fault;

/** Signals a deliberately injected failure so it is never confused with a genuine defect in logs. */
public class InjectedFaultException extends RuntimeException {
    public InjectedFaultException(String message) { super(message); }
}
