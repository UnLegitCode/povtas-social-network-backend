package ru.unlegit.povtassocialnetwork.web;

import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import ru.unlegit.povtassocialnetwork.support.BusinessConflictException;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

@Slf4j
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {
    @ExceptionHandler(org.springframework.web.server.ResponseStatusException.class)
    ProblemDetail status(org.springframework.web.server.ResponseStatusException error) {
        var body = error.getBody();
        body.setProperty("code", HttpStatus.valueOf(body.getStatus()).name());
        return body;
    }

    @ExceptionHandler(NoSuchElementException.class)
    ProblemDetail notFound(NoSuchElementException error) {
        return problem(HttpStatus.NOT_FOUND,
                Objects.toString(error.getMessage(), "Resource not found"));
    }

    @ExceptionHandler(AccessDeniedException.class)
    ProblemDetail accessDenied() {
        return problem(HttpStatus.FORBIDDEN, "Access denied");
    }

    @ExceptionHandler(BusinessConflictException.class)
    ProblemDetail conflict(BusinessConflictException error) {
        return problem(HttpStatus.CONFLICT, error.getMessage());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail integrityConflict() {
        return problem(HttpStatus.CONFLICT, "The operation conflicts with stored data");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail invalidArgument() {
        return problem(HttpStatus.BAD_REQUEST, "Request contains an invalid value");
    }

    @ExceptionHandler(ConstraintViolationException.class)
    ProblemDetail constraintViolation(ConstraintViolationException error) {
        var violations = error.getConstraintViolations().stream()
                .map(violation -> {
                    String path = violation.getPropertyPath().toString();
                    return new Violation(path.substring(path.lastIndexOf('.') + 1), violation.getMessage());
                })
                .toList();
        return validationProblem(violations);
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail unexpected(Exception error) {
        log.error("Unexpected REST request failure", error);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred");
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException error,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        var violations = error.getBindingResult().getAllErrors().stream()
                .map(issue -> new Violation(issue instanceof FieldError field ? field.getField() : issue.getObjectName(),
                        Objects.toString(issue.getDefaultMessage(), "Invalid value")))
                .toList();
        return handleExceptionInternal(error, validationProblem(violations), headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException error,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        if (error.isForReturnValue()) {
            return handleExceptionInternal(error, unexpected(error), headers, status, request);
        }
        var violations = error.getParameterValidationResults().stream()
                .flatMap(result -> result.getResolvableErrors().stream().map(issue ->
                        new Violation(issue instanceof FieldError field ? field.getField()
                                : Objects.toString(result.getMethodParameter().getParameterName(), "parameter"),
                                Objects.toString(issue.getDefaultMessage(), "Invalid value"))))
                .toList();
        return handleExceptionInternal(error, validationProblem(violations), headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException error,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        var problem = problem(status, "Request body must contain valid JSON");
        return handleExceptionInternal(error, problem, headers, status, request);
    }

    private ProblemDetail problem(HttpStatusCode status, String detail) {
        var problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setProperty("code", HttpStatus.valueOf(status.value()).name());
        return problem;
    }

    private ProblemDetail validationProblem(List<Violation> violations) {
        var problem = problem(HttpStatus.BAD_REQUEST, "Request validation failed");
        problem.setProperty("code", "VALIDATION_FAILED");
        problem.setProperty("errors", violations);
        return problem;
    }

    private record Violation(String field, String message) {
    }
}
