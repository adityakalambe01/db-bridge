package com.innodaredevil.dbbridge.api;

import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class ApiExceptionHandler {
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ApiError> status(
        ResponseStatusException exception,
        HttpServletRequest request
    ) {
        HttpStatus status = HttpStatus.resolve(exception.getStatusCode().value());
        if (status == null) status = HttpStatus.INTERNAL_SERVER_ERROR;
        String code = status.is4xxClientError()
            ? "VALIDATION_OR_AUTH_ERROR"
            : "REQUEST_FAILED";
        return ResponseEntity.status(status).body(new ApiError(
            code,
            exception.getReason(),
            Instant.now(),
            request.getRequestURI()
        ));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiError> invalid(
        IllegalArgumentException exception,
        HttpServletRequest request
    ) {
        return ResponseEntity.badRequest().body(new ApiError(
            "INVALID_CONFIGURATION",
            exception.getMessage(),
            Instant.now(),
            request.getRequestURI()
        ));
    }

    @ExceptionHandler(ConnectorException.class)
    public ResponseEntity<ApiError> connector(
        ConnectorException exception,
        HttpServletRequest request
    ) {
        HttpStatus status = exception.category() == ConnectorException.ErrorCategory.AUTHENTICATION
            ? HttpStatus.UNAUTHORIZED
            : HttpStatus.BAD_GATEWAY;
        return ResponseEntity.status(status).body(new ApiError(
            exception.category().name(),
            ConnectionErrorMessages.safeDetail(exception),
            Instant.now(),
            request.getRequestURI()
        ));
    }
}
