package health.ashwadhama.common.exception;

import jakarta.validation.ConstraintViolationException;
import java.time.Instant;
import java.util.Map;
import java.util.TreeMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final String UNEXPECTED = "An unexpected error occurred. Please try again later.";

    public record ErrorResponse(Instant timestamp, int status, String error, String message,
                                Map<String, String> details) {
        public static ErrorResponse of(HttpStatusCode status, String message) {
            HttpStatus known = HttpStatus.resolve(status.value());
            String title = known == null ? "Request Failed" : known.getReasonPhrase();
            return new ErrorResponse(Instant.now(), status.value(), title, message, null);
        }

        public static ErrorResponse forbidden() {
            return of(HttpStatus.FORBIDDEN, "You do not have permission to access this resource");
        }
    }

    // Spring MVC already maps binding exceptions. Override its hook to avoid two handlers
    // competing for MethodArgumentNotValidException.
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        Map<String, String> errors = new TreeMap<>();
        ex.getBindingResult().getFieldErrors().forEach(field ->
            errors.putIfAbsent(field.getField(), field.getDefaultMessage()));
        var response = new ErrorResponse(Instant.now(), status.value(), "Validation Failed",
                "One or more fields have invalid values", errors);
        return super.handleExceptionInternal(ex, response, headers, status, request);
    }

    // Preserve MVC status codes and headers (e.g. Allow on 405) without exposing
    // parser messages, rejected values or framework exception text to callers.
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex, Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String message = switch (ex) {
            case ResponseStatusException e when status.is4xxClientError() && e.getReason() != null ->
                    e.getReason();
            case HttpMessageNotReadableException ignored -> "The request body is missing or invalid";
            case TypeMismatchException ignored -> "A request parameter has an invalid value";
            default -> status.is5xxServerError() ? UNEXPECTED : "The request could not be processed";
        };
        return super.handleExceptionInternal(ex, ErrorResponse.of(status, message), headers, status, request);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorResponse> handleConstraintViolation(ConstraintViolationException ex) {
        Map<String, String> details = new TreeMap<>();
        ex.getConstraintViolations().forEach(v ->
            details.putIfAbsent(v.getPropertyPath().toString(), v.getMessage()));
        return ResponseEntity.badRequest().body(new ErrorResponse(Instant.now(), 400,
                "Invalid Request", "One or more request constraints failed", details));
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ErrorResponse> handleBadCredentials(BadCredentialsException ex) {
        return error(HttpStatus.UNAUTHORIZED, "Invalid email or password");
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDenied(AccessDeniedException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ErrorResponse.forbidden());
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(ResourceNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleConflict(DataIntegrityViolationException ex) {
        return error(HttpStatus.CONFLICT, "Duplicate entry or conflicting reference");
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGeneric(Exception ex) {
        log.error("Unexpected API failure: {}", ex.getClass().getName());
        return error(HttpStatus.INTERNAL_SERVER_ERROR, UNEXPECTED);
    }

    private static ResponseEntity<ErrorResponse> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(ErrorResponse.of(status, message));
    }
}
