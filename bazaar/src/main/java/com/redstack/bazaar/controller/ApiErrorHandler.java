package com.redstack.bazaar.controller;

import com.redstack.bazaar.dto.ApiErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class ApiErrorHandler {

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ApiErrorResponse> handleApiError(
            ResponseStatusException exception,
            HttpServletRequest request
    ) {
        int status = exception.getStatusCode().value();
        HttpStatus knownStatus = HttpStatus.resolve(status);
        String code = knownStatus == null ? "HTTP_ERROR" : knownStatus.name();

        String message = exception.getReason();
        if (status >= 500 || message == null) {
            message = "The request could not be processed";
        }

        ApiErrorResponse response = new ApiErrorResponse(
                status, code, message, request.getRequestURI()
        );

        return ResponseEntity.status(status).body(response);
    }

    /** Bean-validation failures (@Valid request bodies) in the shared error shape. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidation(
            MethodArgumentNotValidException exception,
            HttpServletRequest request
    ) {
        String message = exception.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .orElse("Validation failed");

        return ResponseEntity.badRequest().body(new ApiErrorResponse(
                HttpStatus.BAD_REQUEST.value(), HttpStatus.BAD_REQUEST.name(),
                message, request.getRequestURI()));
    }

    /** Invalid input such as an unparseable barcode sequence. */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiErrorResponse> handleIllegalArgument(
            IllegalArgumentException exception,
            HttpServletRequest request
    ) {
        String message = exception.getMessage() != null
                ? exception.getMessage() : "Invalid request";

        return ResponseEntity.badRequest().body(new ApiErrorResponse(
                HttpStatus.BAD_REQUEST.value(), HttpStatus.BAD_REQUEST.name(),
                message, request.getRequestURI()));
    }
}