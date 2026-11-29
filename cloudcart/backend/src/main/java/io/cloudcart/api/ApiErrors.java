package io.cloudcart.api;

import io.cloudcart.domain.InsufficientStockException;
import io.cloudcart.fault.FaultLabDisabledException;
import io.cloudcart.fault.InjectedFaultException;
import io.cloudcart.security.UnauthorizedException;
import io.cloudcart.service.NotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** RFC 7807 problem responses with explicit status codes (REQ-I01). */
@RestControllerAdvice
public class ApiErrors {
    @ExceptionHandler(NotFoundException.class)
    ProblemDetail notFound(NotFoundException e) { return pd(HttpStatus.NOT_FOUND, e.getMessage()); }

    @ExceptionHandler(InsufficientStockException.class)
    ProblemDetail stock(InsufficientStockException e) { return pd(HttpStatus.CONFLICT, e.getMessage()); }

    @ExceptionHandler(UnauthorizedException.class)
    ProblemDetail unauthorized(UnauthorizedException e) { return pd(HttpStatus.UNAUTHORIZED, e.getMessage()); }

    @ExceptionHandler(FaultLabDisabledException.class)
    ProblemDetail disabled(FaultLabDisabledException e) { return pd(HttpStatus.FORBIDDEN, e.getMessage()); }

    @ExceptionHandler(InjectedFaultException.class)
    ProblemDetail injected(InjectedFaultException e) { return pd(HttpStatus.INTERNAL_SERVER_ERROR, e.getMessage()); }

    @ExceptionHandler({MethodArgumentNotValidException.class, IllegalArgumentException.class})
    ProblemDetail invalid(Exception e) { return pd(HttpStatus.BAD_REQUEST, e.getMessage()); }

    private static ProblemDetail pd(HttpStatus s, String detail) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(s, detail);
        p.setTitle(s.getReasonPhrase());
        return p;
    }
}
