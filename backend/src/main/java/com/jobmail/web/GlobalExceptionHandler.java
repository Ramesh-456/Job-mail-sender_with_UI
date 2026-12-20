package com.jobmail.web;

import com.jobmail.exception.BusyException;
import com.jobmail.exception.ConfigurationException;
import com.jobmail.exception.FatalMailException;
import com.jobmail.exception.JobMailException;
import com.jobmail.exception.RequestValidationException;
import com.jobmail.exception.RequestValidationException.FieldIssue;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.time.Instant;
import java.util.List;

/** Turns every failure into the same JSON shape ({@link ApiError}) so the UI can always show a useful message. */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    public record ApiError(Instant timestamp, int status, String error, String message, List<FieldIssue> fieldErrors) {
    }

    @ExceptionHandler(RequestValidationException.class)
    ResponseEntity<ApiError> validation(RequestValidationException e) {
        return build(HttpStatus.BAD_REQUEST, e.getMessage(), e.getIssues());
    }

    @ExceptionHandler(BusyException.class)
    ResponseEntity<ApiError> busy(BusyException e) {
        return build(HttpStatus.CONFLICT, e.getMessage(), List.of());
    }

    @ExceptionHandler(ConfigurationException.class)
    ResponseEntity<ApiError> configuration(ConfigurationException e) {
        log.error("Configuration problem: {}", e.getMessage());
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "Server configuration problem: " + e.getMessage(), List.of());
    }

    @ExceptionHandler(FatalMailException.class)
    ResponseEntity<ApiError> smtp(FatalMailException e) {
        log.error("SMTP failure: {}", e.getMessage());
        return build(HttpStatus.BAD_GATEWAY, e.getMessage(), List.of());
    }

    @ExceptionHandler(JobMailException.class)
    ResponseEntity<ApiError> application(JobMailException e) {
        log.error("Request failed: {}", e.getMessage(), e);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, e.getMessage(), List.of());
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiError> unexpected(Exception e) {
        log.error("Unexpected error", e);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected server error - see the server log", List.of());
    }

    /** Spring's own errors (malformed JSON, wrong method, unsupported media type...) share the same shape. */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
                                                             HttpStatusCode statusCode, WebRequest request) {
        HttpStatus status = HttpStatus.resolve(statusCode.value());
        String message = body instanceof ProblemDetail pd && pd.getDetail() != null
                ? pd.getDetail() : (status != null ? status.getReasonPhrase() : "Request failed");
        if (statusCode.value() == 400) {
            message = "Malformed request: " + message;
        }
        return ResponseEntity.status(statusCode).headers(headers)
                .body(new ApiError(Instant.now(), statusCode.value(),
                        status != null ? status.getReasonPhrase() : "Error", message, List.of()));
    }

    private static ResponseEntity<ApiError> build(HttpStatus status, String message, List<FieldIssue> issues) {
        return ResponseEntity.status(status)
                .body(new ApiError(Instant.now(), status.value(), status.getReasonPhrase(), message, issues));
    }
}
