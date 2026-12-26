package com.doubleclick.marktinhome.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    ResponseEntity<ApiResponse<Object>> handleApi(ApiException e) {
        return ResponseEntity.status(e.getStatus()).body(ApiResponse.error(e.getMessage(), e.getData()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiResponse<Object>> handleValidation(MethodArgumentNotValidException e) {
        Map<String, List<String>> errors = new LinkedHashMap<>();
        e.getBindingResult().getFieldErrors().forEach(fe ->
                errors.computeIfAbsent(fe.getField(), k -> new ArrayList<>()).add(fe.getDefaultMessage()));
        e.getBindingResult().getGlobalErrors().forEach(ge ->
                errors.computeIfAbsent(ge.getObjectName(), k -> new ArrayList<>()).add(ge.getDefaultMessage()));
        return unprocessable("The given data was invalid", Map.of("errors", errors));
    }

    /**
     * A foreign-key (1451/1452/1216/1217) or unique (1062) violation tripped by a concurrent change (for example a product
     * added to a category being deleted) is a 409. Any other integrity failure (overflow, value too long, ...)
     * is permanent and falls through to the generic 500.
     */
    @ExceptionHandler(org.springframework.dao.DataIntegrityViolationException.class)
    ResponseEntity<ApiResponse<Object>> handleIntegrity(org.springframework.dao.DataIntegrityViolationException e)
            throws Exception {
        if (isConflict(e)) {
            log.warn("Constraint violation", e);
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiResponse.error("That conflicts with a recent change. Please try again.", null));
        }
        return handleOther(e);
    }

    /**
     * True when an SQLException in the cause chain carries a MariaDB/MySQL duplicate-key (1062) or foreign-key
     * (1451/1452, and the older 1216/1217) vendor code.
     */
    public static boolean isConflict(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause() == t ? null : t.getCause()) {
            if (t instanceof java.sql.SQLException sql) {
                switch (sql.getErrorCode()) {
                    case 1062, 1451, 1452, 1216, 1217:
                        return true;
                    default:
                        break;
                }
            }
        }
        return false;
    }

    @ExceptionHandler({NoResourceFoundException.class, NoHandlerFoundException.class})
    ResponseEntity<ApiResponse<Object>> handleUnknownRoute(Exception e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error("Not found.", null));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<ApiResponse<Object>> handleTooLarge(MaxUploadSizeExceededException e) {
        String message = "The file is too large.";
        return unprocessable(message, Map.of("errors", Map.of("file", List.of(message))));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ApiResponse<Object>> handleUnreadable(HttpMessageNotReadableException e) {
        String message = "The request body is missing or malformed";
        return unprocessable(message, Map.of("errors", Map.of("body", List.of(message))));
    }

    @ExceptionHandler(TypeMismatchException.class)
    ResponseEntity<ApiResponse<Object>> handleTypeMismatch(TypeMismatchException e) {
        String name = e instanceof MethodArgumentTypeMismatchException m ? m.getName() : e.getPropertyName();
        return fieldError(name != null ? name : "parameter", "Invalid value.");
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    ResponseEntity<ApiResponse<Object>> handleMissingParam(MissingServletRequestParameterException e) {
        return fieldError(e.getParameterName(), "This field is required.");
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    ResponseEntity<ApiResponse<Object>> handleMissingPart(MissingServletRequestPartException e) {
        return fieldError(e.getRequestPartName(), "This field is required.");
    }

    @ExceptionHandler(MultipartException.class)
    ResponseEntity<ApiResponse<Object>> handleMultipart(MultipartException e) {
        return fieldError("file", "The upload could not be processed.");
    }

    private static ResponseEntity<ApiResponse<Object>> fieldError(String field, String message) {
        return unprocessable(message, Map.of("errors", Map.of(field, List.of(message))));
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiResponse<Object>> handleOther(Exception e) throws Exception {
        if (e instanceof org.springframework.security.core.AuthenticationException
                || e instanceof org.springframework.security.access.AccessDeniedException) {
            throw e; // handled by the security entry point / access denied handler (401 / 403)
        }
        if (e instanceof org.springframework.web.ErrorResponse er) {
            HttpStatus status = HttpStatus.resolve(er.getStatusCode().value());
            return ResponseEntity.status(er.getStatusCode()).headers(er.getHeaders())
                    .body(ApiResponse.error(messageFor(status), null));
        }
        log.error("Unhandled exception", e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("Something went wrong.", null));
    }

    /** User-readable message for a framework-defined status; shared with the /error controller. */
    static String messageFor(HttpStatus status) {
        if (status == null) return "Something went wrong.";
        return switch (status) {
            case BAD_REQUEST -> "The request could not be understood.";
            case NOT_FOUND -> "Not found.";
            case METHOD_NOT_ALLOWED -> "This action isn't supported.";
            case NOT_ACCEPTABLE -> "Not acceptable.";
            case UNSUPPORTED_MEDIA_TYPE -> "Unsupported content type.";
            case UNAUTHORIZED -> "Please sign in again.";
            case FORBIDDEN -> "You are not allowed to do this.";
            case CONTENT_TOO_LARGE -> "The file is too large.";
            case UNPROCESSABLE_CONTENT -> "The given data was invalid";
            default -> status.is5xxServerError() ? "Something went wrong." : "The request failed.";
        };
    }

    private static ResponseEntity<ApiResponse<Object>> unprocessable(String message, Object data) {
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_CONTENT).body(ApiResponse.error(message, data));
    }
}
