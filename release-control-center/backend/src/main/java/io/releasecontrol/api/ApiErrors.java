package io.releasecontrol.api;

import io.releasecontrol.dora.DuplicateTerminalEventException;
import io.releasecontrol.rollout.ActionGuard;
import io.releasecontrol.rollout.ActionRejectedException;
import io.releasecontrol.rollout.RolloutService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiErrors {
    @ExceptionHandler(RolloutService.NotFound.class)
    ProblemDetail notFound(RuntimeException e) { return pd(HttpStatus.NOT_FOUND, e.getMessage()); }

    @ExceptionHandler(ActionRejectedException.class)
    ProblemDetail rejected(RuntimeException e) { return pd(HttpStatus.CONFLICT, e.getMessage()); }

    @ExceptionHandler(DuplicateTerminalEventException.class)
    ProblemDetail duplicate(RuntimeException e) { return pd(HttpStatus.CONFLICT, e.getMessage()); }

    @ExceptionHandler(ActionGuard.ActionThrottledException.class)
    ProblemDetail throttled(RuntimeException e) { return pd(HttpStatus.TOO_MANY_REQUESTS, e.getMessage()); }

    @ExceptionHandler({IllegalArgumentException.class, MethodArgumentNotValidException.class})
    ProblemDetail bad(Exception e) { return pd(HttpStatus.BAD_REQUEST, e.getMessage()); }

    private static ProblemDetail pd(HttpStatus s, String d) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(s, d);
        p.setTitle(s.getReasonPhrase());
        return p;
    }
}
