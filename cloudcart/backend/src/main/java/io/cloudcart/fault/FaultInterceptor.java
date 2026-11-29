package io.cloudcart.fault;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Applies request-level faults (HIGH_LATENCY, HTTP_ERRORS) to business APIs only.
 * TRANSACTION_FAILURE is applied inside the order service so inventory stays consistent.
 */
@Component
public class FaultInterceptor implements HandlerInterceptor {
    private final FaultController faults;

    public FaultInterceptor(FaultController faults) {
        this.faults = faults;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        FaultMode mode = faults.effectiveMode();
        if (mode == FaultMode.HIGH_LATENCY) {
            Thread.sleep(faults.latency().toMillis());
        }
        if (faults.shouldFailRequest()) {
            throw new InjectedFaultException("Injected HTTP 500 (fault lab: HTTP_ERRORS)");
        }
        return true;
    }
}
