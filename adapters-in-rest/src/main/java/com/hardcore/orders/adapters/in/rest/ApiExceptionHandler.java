package com.hardcore.orders.adapters.in.rest;

import com.hardcore.orders.domain.IllegalOrderTransitionException;
import java.net.URI;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Maps validation and domain errors to RFC 9457 Problem Details, so the API returns consistent,
 * machine-readable error bodies.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    private static final URI VALIDATION_TYPE = URI.create("urn:order-service:validation-error");
    private static final URI NOT_FOUND_TYPE = URI.create("urn:order-service:order-not-found");
    private static final URI CONFLICT_TYPE = URI.create("urn:order-service:state-conflict");

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail onInvalidBody(MethodArgumentNotValidException ex) {
        List<String> errors =
                ex.getBindingResult().getFieldErrors().stream()
                        .map(ApiExceptionHandler::formatFieldError)
                        .toList();
        ProblemDetail problem =
                ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Request validation failed");
        problem.setTitle("Validation error");
        problem.setType(VALIDATION_TYPE);
        problem.setProperty("errors", errors);
        return problem;
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    ProblemDetail onMissingHeader(MissingRequestHeaderException ex) {
        ProblemDetail problem =
                ProblemDetail.forStatusAndDetail(
                        HttpStatus.BAD_REQUEST, "Missing required header: " + ex.getHeaderName());
        problem.setTitle("Validation error");
        problem.setType(VALIDATION_TYPE);
        return problem;
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail onIllegalArgument(IllegalArgumentException ex) {
        ProblemDetail problem =
                ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        problem.setTitle("Validation error");
        problem.setType(VALIDATION_TYPE);
        return problem;
    }

    @ExceptionHandler(OrderNotFoundException.class)
    ProblemDetail onNotFound(OrderNotFoundException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problem.setTitle("Order not found");
        problem.setType(NOT_FOUND_TYPE);
        return problem;
    }

    @ExceptionHandler(IllegalOrderTransitionException.class)
    ProblemDetail onIllegalTransition(IllegalOrderTransitionException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        problem.setTitle("Order state conflict");
        problem.setType(CONFLICT_TYPE);
        return problem;
    }

    private static String formatFieldError(FieldError error) {
        return error.getField() + ": " + error.getDefaultMessage();
    }
}
