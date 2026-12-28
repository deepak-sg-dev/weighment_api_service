package com.suguna.weighment_api_service.exception;

import com.suguna.weighment_api_service.config.ApiResponseProperties;
import com.suguna.weighment_api_service.constants.ErrorCode;
import com.suguna.weighment_api_service.dto.common.CommonApiResponse;
import com.suguna.weighment_api_service.dto.common.FieldErrorDetail;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final String FIELD_ERRORS_KEY = "fieldErrors";

    private final ApiResponseProperties responseProperties;

    public GlobalExceptionHandler(ApiResponseProperties responseProperties) {
        this.responseProperties = responseProperties;
    }

    @ExceptionHandler(BusinessValidationException.class)
    public ResponseEntity<CommonApiResponse<Void>> handleBusinessValidation(
            BusinessValidationException ex,
            WebRequest request) {
        return buildErrorResponse(
                HttpStatus.valueOf(422),
                ex.getErrorCode(),
                ex.getMessage(),
                ex.getDetails(),
                request);
    }

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<CommonApiResponse<Void>> handleApiException(ApiException ex, WebRequest request) {
        return buildErrorResponse(
                ex.getErrorCode().getHttpStatus(),
                ex.getErrorCode().getErrorCode(),
                ex.getMessage(),
                ex.getDetails(),
                request);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<CommonApiResponse<Void>> handleValidation(
            MethodArgumentNotValidException ex,
            WebRequest request) {
        List<FieldErrorDetail> fieldErrors = ex.getBindingResult().getFieldErrors().stream()
                .map(this::toFieldErrorDetail)
                .toList();
        Map<String, Object> details = new HashMap<>();
        details.put(FIELD_ERRORS_KEY, fieldErrors);
        return buildErrorResponse(
                ErrorCode.VALIDATION_FAILED.getHttpStatus(),
                ErrorCode.VALIDATION_FAILED.getErrorCode(),
                ErrorCode.VALIDATION_FAILED.getDefaultMessage(),
                details,
                request);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<CommonApiResponse<Void>> handleConstraintViolation(
            ConstraintViolationException ex,
            WebRequest request) {
        List<FieldErrorDetail> fieldErrors = ex.getConstraintViolations().stream()
                .map(v -> {
                    FieldErrorDetail detail = new FieldErrorDetail();
                    detail.setField(v.getPropertyPath().toString());
                    detail.setMessage(v.getMessage());
                    detail.setRejectedValue(v.getInvalidValue());
                    return detail;
                })
                .toList();
        Map<String, Object> details = new HashMap<>();
        details.put(FIELD_ERRORS_KEY, fieldErrors);
        return buildErrorResponse(
                ErrorCode.VALIDATION_FAILED.getHttpStatus(),
                ErrorCode.VALIDATION_FAILED.getErrorCode(),
                ErrorCode.VALIDATION_FAILED.getDefaultMessage(),
                details,
                request);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<CommonApiResponse<Void>> handleAccessDenied(
            AccessDeniedException ex,
            WebRequest request) {
        return buildErrorResponse(
                ErrorCode.FORBIDDEN.getHttpStatus(),
                ErrorCode.FORBIDDEN.getErrorCode(),
                ErrorCode.FORBIDDEN.getDefaultMessage(),
                Map.of(),
                request);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<CommonApiResponse<Void>> handleMaxUploadSize(
            MaxUploadSizeExceededException ex,
            WebRequest request) {
        return buildErrorResponse(
                ErrorCode.BAD_REQUEST.getHttpStatus(),
                ErrorCode.BAD_REQUEST.getErrorCode(),
                "Image exceeds maximum allowed upload size",
                Map.of(),
                request);
    }

    @ExceptionHandler(MultipartException.class)
    public ResponseEntity<CommonApiResponse<Void>> handleMultipart(
            MultipartException ex,
            WebRequest request) {
        log.debug("Multipart request failed: {}", ex.getMessage());
        return buildErrorResponse(
                ErrorCode.BAD_REQUEST.getHttpStatus(),
                ErrorCode.BAD_REQUEST.getErrorCode(),
                "Invalid multipart upload; send photo as multipart/form-data with field name photo, photos, signature, or customerPhoto",
                Map.of(),
                request);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<CommonApiResponse<Void>> handleUnreadableBody(
            HttpMessageNotReadableException ex,
            WebRequest request) {
        log.debug("Unreadable request body: {}", ex.getMessage());
        return buildErrorResponse(
                ErrorCode.INVALID_JSON.getHttpStatus(),
                ErrorCode.INVALID_JSON.getErrorCode(),
                ErrorCode.INVALID_JSON.getDefaultMessage(),
                Map.of(),
                request);
    }
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<CommonApiResponse<Void>> handleMethodNotSupported(
            HttpRequestMethodNotSupportedException ex, WebRequest request) {
        log.warn("HTTP method not supported on {}: {}", resolveRequestPath(request), ex.getMessage());
        Map<String, Object> details = new HashMap<>();
        details.put("method", ex.getMethod());
        if (ex.getSupportedHttpMethods() != null && !ex.getSupportedHttpMethods().isEmpty()) {
            details.put(
                    "supportedMethods",
                    ex.getSupportedHttpMethods().stream().map(Object::toString).sorted().toList());
        }
        return buildErrorResponse(
                HttpStatus.METHOD_NOT_ALLOWED,
                ErrorCode.BAD_REQUEST.getErrorCode(),
                ex.getMessage(),
                details,
                request);
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<CommonApiResponse<Void>> handleDataAccess(DataAccessException ex, WebRequest request) {
        log.error("Database error on {}", resolveRequestPath(request), ex);
        Throwable root = ex.getMostSpecificCause();
        String message;
        Map<String, Object> details;
        if (responseProperties.isMaskInternalErrors()) {
            message = "Database operation failed";
            details = Map.of();
        } else {
            message = root != null && root.getMessage() != null ? root.getMessage() : ex.getMessage();
            details = new HashMap<>();
            if (root != null && root.getMessage() != null) {
                details.put("databaseMessage", root.getMessage());
            }
        }
        return buildErrorResponse(
                ErrorCode.INTERNAL_ERROR.getHttpStatus(),
                ErrorCode.INTERNAL_ERROR.getErrorCode(),
                message,
                details,
                request);
    }

    @ExceptionHandler(AsyncRequestNotUsableException.class)
    public ResponseEntity<Void> handleClientDisconnect(AsyncRequestNotUsableException ex) {
        log.warn(
                "Client closed the connection before the response finished (app timeout, navigation away, or proxy limit). "
                        + "Common on slow GET /weighment/schedules — use lookbackDays, deploy retail batch list SQL, or raise client read timeout.");
        if (log.isDebugEnabled()) {
            log.debug("Client disconnect detail", ex);
        }
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    @ExceptionHandler(NullPointerException.class)
    public ResponseEntity<CommonApiResponse<Void>> handleNullPointer(
            NullPointerException ex, WebRequest request) {
        log.error("Null pointer on {}", resolveRequestPath(request), ex);
        String message = responseProperties.isMaskInternalErrors()
                ? ErrorCode.INTERNAL_ERROR.getDefaultMessage()
                : (ex.getMessage() == null ? ErrorCode.INTERNAL_ERROR.getDefaultMessage() : ex.getMessage());
        return buildErrorResponse(
                ErrorCode.INTERNAL_ERROR.getHttpStatus(),
                ErrorCode.INTERNAL_ERROR.getErrorCode(),
                message,
                Map.of(),
                request);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<CommonApiResponse<Void>> handleResponseStatus(
            ResponseStatusException ex,
            WebRequest request) {
        HttpStatus status = HttpStatus.valueOf(ex.getStatusCode().value());
        String errorCode = switch (status) {
            case BAD_REQUEST -> ErrorCode.BAD_REQUEST.getErrorCode();
            case NOT_FOUND -> "NOT_FOUND";
            case FORBIDDEN -> ErrorCode.FORBIDDEN.getErrorCode();
            case UNAUTHORIZED -> "UNAUTHORIZED";
            default -> status.name();
        };
        String message = ex.getReason() != null ? ex.getReason() : status.getReasonPhrase();
        return buildErrorResponse(
                status,
                errorCode,
                message,
                Map.of(),
                request);
    }

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<CommonApiResponse<Void>> handleRuntimeException(
            RuntimeException ex,
            WebRequest request) {
        if (ex.getClass() == RuntimeException.class) {
            return buildErrorResponse(
                    HttpStatus.UNAUTHORIZED,
                    "INVALID_CREDENTIALS",
                    ex.getMessage(),
                    Map.of(),
                    request);
        }
        log.error("Unhandled runtime exception on {}", resolveRequestPath(request), ex);
        String message = responseProperties.isMaskInternalErrors()
                ? ErrorCode.INTERNAL_ERROR.getDefaultMessage()
                : (ex.getMessage() == null ? ErrorCode.INTERNAL_ERROR.getDefaultMessage() : ex.getMessage());
        return buildErrorResponse(
                ErrorCode.INTERNAL_ERROR.getHttpStatus(),
                ErrorCode.INTERNAL_ERROR.getErrorCode(),
                message,
                Map.of(),
                request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<CommonApiResponse<Void>> handleUnexpected(Exception ex, WebRequest request) {
        log.error("Unhandled exception on {}", resolveRequestPath(request), ex);
        String message = responseProperties.isMaskInternalErrors()
                ? ErrorCode.INTERNAL_ERROR.getDefaultMessage()
                : ex.getMessage();
        Map<String, Object> details = new HashMap<>();
        if (!responseProperties.isMaskInternalErrors()) {
            details.put("causeType", ex.getClass().getSimpleName());
        }
        return buildErrorResponse(
                ErrorCode.INTERNAL_ERROR.getHttpStatus(),
                ErrorCode.INTERNAL_ERROR.getErrorCode(),
                message,
                details,
                request);
    }

    private FieldErrorDetail toFieldErrorDetail(FieldError fieldError) {
        FieldErrorDetail detail = new FieldErrorDetail();
        detail.setField(fieldError.getField());
        detail.setMessage(fieldError.getDefaultMessage());
        detail.setRejectedValue(fieldError.getRejectedValue());
        return detail;
    }

    private ResponseEntity<CommonApiResponse<Void>> buildErrorResponse(
            HttpStatus httpStatus,
            String errorCode,
            String message,
            Map<String, Object> details,
            WebRequest request) {
        CommonApiResponse<Void> body = new CommonApiResponse<>();
        body.setSuccess(false);
        body.setErrorCode(errorCode);
        body.setMessage(message);
        body.setDetails(details == null || details.isEmpty() ? Map.of() : details);
        if (responseProperties.isIncludeTimestamp()) {
            body.setTimestamp(Instant.now());
        }
        if (responseProperties.isIncludePath()) {
            body.setPath(resolveRequestPath(request));
        }
        return ResponseEntity.status(httpStatus).body(body);
    }

    private String resolveRequestPath(WebRequest request) {
        String description = request.getDescription(false);
        if (description.startsWith("uri=")) {
            return description.substring(4);
        }
        return description;
    }
}
