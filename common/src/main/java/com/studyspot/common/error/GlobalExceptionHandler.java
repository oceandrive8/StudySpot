package com.studyspot.common.error;

import com.studyspot.common.web.Headers;
import java.net.URI;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * One error format for every servlet service: RFC 7807 ProblemDetail
 * (Content-Type application/problem+json) with extra properties
 * {@code timestamp}, {@code correlationId} and, for validation errors, {@code errors}.
 *
 * <p>Registered automatically by {@link CommonErrorAutoConfiguration}.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ProblemDetail> handleApi(ApiException ex, WebRequest request) {
        return problem(ex.getStatus(), ex.getTitle(), ex.getMessage(), request);
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<ProblemDetail> handleOptimisticLock(OptimisticLockingFailureException ex, WebRequest request) {
        return problem(HttpStatus.CONFLICT, "Conflict",
                "The resource was changed by another request, reload and try again", request);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ProblemDetail> handleDataIntegrity(DataIntegrityViolationException ex, WebRequest request) {
        return problem(HttpStatus.CONFLICT, "Conflict", "The request violates a data constraint", request);
    }

    /**
     * Last resort: 500 without leaking internals. Security exceptions are re-thrown so
     * Spring Security still answers 401/403 (otherwise @PreAuthorize failures became 500).
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleUnexpected(Exception ex, WebRequest request) throws Exception {
        if (ex instanceof AccessDeniedException || ex instanceof AuthenticationException) {
            throw ex;
        }
        log.error("Unexpected error", ex);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "Internal error",
                "Unexpected error, contact support with the correlation id", request);
    }

    /** Bean validation errors: 400 with a field -> message map. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
                                                                  HttpHeaders headers, HttpStatusCode status,
                                                                  WebRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError fe : ex.getBindingResult().getFieldErrors()) {
            errors.putIfAbsent(fe.getField(), fe.getDefaultMessage());
        }
        ex.getBody().setTitle("Validation failed");
        ex.getBody().setDetail("One or more fields are invalid");
        ex.getBody().setProperty("errors", errors);
        return super.handleMethodArgumentNotValid(ex, headers, status, request);
    }

    /** Adds timestamp and correlation id to the ProblemDetails Spring builds itself (400, 405, 415...). */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
                                                             HttpStatusCode statusCode, WebRequest request) {
        ResponseEntity<Object> response = super.handleExceptionInternal(ex, body, headers, statusCode, request);
        if (response != null && response.getBody() instanceof ProblemDetail pd) {
            enrich(pd, request);
        }
        return response;
    }

    private ResponseEntity<ProblemDetail> problem(HttpStatus status, String title, String detail, WebRequest request) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(status, detail);
        pd.setTitle(title);
        enrich(pd, request);
        return ResponseEntity.status(status).body(pd);
    }

    private static void enrich(ProblemDetail pd, WebRequest request) {
        if (pd.getInstance() == null) {
            String path = request.getDescription(false).replace("uri=", "");
            pd.setInstance(URI.create(path));
        }
        pd.setProperty("timestamp", Instant.now().toString());
        String correlationId = request.getHeader(Headers.CORRELATION_ID);
        if (correlationId != null) {
            pd.setProperty("correlationId", correlationId);
        }
    }
}
