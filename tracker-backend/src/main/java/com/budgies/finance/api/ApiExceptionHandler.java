package com.budgies.finance.api;

import com.budgies.finance.api.logging.ApiErrorLogger;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;

@RestControllerAdvice
public class ApiExceptionHandler {

    private static final String UNEXPECTED_ERROR_MESSAGE = "An unexpected error occurred.";

    private final ApiErrorLogger errorLogger;

    public ApiExceptionHandler(ApiErrorLogger errorLogger) {
        this.errorLogger = errorLogger;
    }

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ApiError> handleApiException(ApiException exception) {
        return logAndRespond(exception.getStatus(), exception.getMessage(), exception);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidationException(MethodArgumentNotValidException exception) {
        String message = exception.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .findFirst()
                .orElse("Request validation failed.");
        return logAndRespond(HttpStatus.BAD_REQUEST, message, exception);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleUnreadableRequest(HttpMessageNotReadableException exception) {
        return logAndRespond(HttpStatus.BAD_REQUEST, "Request body is invalid.", exception);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiError> handleOversizedUpload(MaxUploadSizeExceededException exception) {
        return logAndRespond(HttpStatus.BAD_REQUEST, "CSV file must be 5 MB or smaller.", exception);
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<ApiError> handleConcurrentUpdate(ObjectOptimisticLockingFailureException exception) {
        return logAndRespond(
                HttpStatus.CONFLICT,
                "The account changed during this request. Please try again.",
                exception
        );
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnexpectedException(Exception exception) {
        if (exception instanceof ErrorResponse errorResponse) {
            HttpStatusCode status = errorResponse.getStatusCode();
            String message = status.is5xxServerError()
                    ? UNEXPECTED_ERROR_MESSAGE
                    : "Request could not be processed.";
            return logAndRespond(status, message, exception);
        }
        return logAndRespond(HttpStatus.INTERNAL_SERVER_ERROR, UNEXPECTED_ERROR_MESSAGE, exception);
    }

    private ResponseEntity<ApiError> logAndRespond(HttpStatusCode status, String message, Exception exception) {
        errorLogger.logRequestError(status, exception, message);
        return ResponseEntity.status(status)
                .body(new ApiError(Instant.now(), status.value(), message));
    }
}
