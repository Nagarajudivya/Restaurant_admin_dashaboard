package com.restaurantqr.common.exception;

import com.restaurantqr.common.exception.ApiError.FieldViolation;
import com.restaurantqr.common.web.RequestIdFilter;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.util.DisconnectedClientHelper;

/**
 * Converts every exception into an {@link ApiError}. The parent class already maps Spring MVC's own
 * exceptions to the right status; only the body format is replaced here.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(ApiException.class)
    ResponseEntity<Object> handleApiException(ApiException ex, WebRequest request) {
        return respond(ex.getStatus(), new HttpHeaders(), ex.getCode(), ex.getMessage(), List.of(), request);
    }

    @ExceptionHandler(InvalidFieldException.class)
    ResponseEntity<Object> handleInvalidField(InvalidFieldException ex, WebRequest request) {
        return respond(ex.getStatus(), new HttpHeaders(), ex.getCode(), "Request validation failed",
                List.of(new FieldViolation(ex.getField(), ex.getMessage())), request);
    }

    @ExceptionHandler(AuthenticationException.class)
    ResponseEntity<Object> handleAuthentication(AuthenticationException ex, WebRequest request) {
        return respond(HttpStatus.UNAUTHORIZED, new HttpHeaders(), "UNAUTHORIZED",
                "Please log in to continue", List.of(), request);
    }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<Object> handleAccessDenied(AccessDeniedException ex, WebRequest request) {
        return respond(HttpStatus.FORBIDDEN, new HttpHeaders(), "FORBIDDEN",
                "You do not have permission to do this", List.of(), request);
    }

    /** Safety net for constraints hit by simultaneous requests; services check the usual cases first. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<Object> handleDataIntegrity(DataIntegrityViolationException ex, WebRequest request) {
        // SQLSTATE class 22 means the value itself is impossible, such as text with a NUL character.
        if (NestedExceptionUtils.getMostSpecificCause(ex) instanceof SQLException cause
                && cause.getSQLState() != null && cause.getSQLState().startsWith("22")) {
            return respond(HttpStatus.BAD_REQUEST, new HttpHeaders(), "INVALID_VALUE",
                    "The request contains a value that cannot be used", List.of(), request);
        }
        log.warn("Database constraint violated", ex);
        return respond(HttpStatus.CONFLICT, new HttpHeaders(), "CONFLICT",
                "This conflicts with existing data. Please refresh and try again.", List.of(), request);
    }

    /** Two people changed the same row at the same moment. The first one succeeded. */
    @ExceptionHandler(OptimisticLockingFailureException.class)
    ResponseEntity<Object> handleOptimisticLock(OptimisticLockingFailureException ex, WebRequest request) {
        return respond(HttpStatus.CONFLICT, new HttpHeaders(), "CHANGED_BY_SOMEONE_ELSE",
                "Someone else changed this at the same moment. Please check it again.", List.of(), request);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Object> handleUnexpected(Exception ex, WebRequest request) {
        if (DisconnectedClientHelper.isClientDisconnectedException(ex)) {
            // A phone lost its connection or left the page. Nobody is waiting for an answer.
            log.debug("Client disconnected: {}", ex.toString());
            return null;
        }
        // Full details go to the log only; the client gets the request ID to report.
        log.error("Unhandled exception", ex);
        return respond(HttpStatus.INTERNAL_SERVER_ERROR, new HttpHeaders(), "INTERNAL_ERROR",
                "Something went wrong. Please try again.", List.of(), request);
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<FieldViolation> violations = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> new FieldViolation(error.getField(), error.getDefaultMessage()))
                .toList();
        return respond(status, headers, "VALIDATION_FAILED", "Request validation failed", violations, request);
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex, Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        if (status.is5xxServerError()) {
            return handleUnexpected(ex, request);
        }
        HttpStatus known = HttpStatus.resolve(status.value());
        String code = known != null ? known.name() : "REQUEST_FAILED";
        return respond(status, headers, code, detailOf(ex, body), List.of(), request);
    }

    private static String detailOf(Exception ex, Object body) {
        ProblemDetail problem = body instanceof ProblemDetail detail ? detail
                : ex instanceof ErrorResponse response ? response.getBody() : null;
        return problem != null && problem.getDetail() != null ? problem.getDetail() : "Request failed";
    }

    private static ResponseEntity<Object> respond(
            HttpStatusCode status, HttpHeaders headers, String code, String message,
            List<FieldViolation> violations, WebRequest request) {
        String path = ((ServletWebRequest) request).getRequest().getRequestURI();
        ApiError error = new ApiError(Instant.now(), status.value(), code, message, path,
                MDC.get(RequestIdFilter.MDC_KEY), violations);
        return ResponseEntity.status(status).headers(headers).body(error);
    }
}
