package com.redstack.bazaar.controller;

import com.redstack.bazaar.dto.ApiErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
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
    public ResponseEntity<ApiErrorResponse> handleValidationError(
            MethodArgumentNotValidException exception,
            HttpServletRequest request
    ) {
        String message = exception.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(error -> error.getDefaultMessage())
                .orElse("The request is invalid");

        return badRequest(message, request);
    }

    /** Invalid input such as an unparseable barcode sequence. */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiErrorResponse> handleIllegalArgument(
            IllegalArgumentException exception,
            HttpServletRequest request
    ) {
        String message = exception.getMessage() != null
                ? exception.getMessage() : "Invalid request";

        return badRequest(message, request);
    }

    /** Missing or mistyped query parameter, e.g. GET /api/scanner/decode without ?input=. */
    @ExceptionHandler({
            org.springframework.web.bind.MissingServletRequestParameterException.class,
            org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class
    })
    public ResponseEntity<ApiErrorResponse> handleBadParameter(
            Exception exception,
            HttpServletRequest request
    ) {
        String message = exception instanceof
                org.springframework.web.bind.MissingServletRequestParameterException missing
                ? "Query parameter '" + missing.getParameterName() + "' is required"
                : "Invalid value for query parameter '"
                + ((org.springframework.web.method.annotation.MethodArgumentTypeMismatchException) exception).getName() + "'";
        return badRequest(message, request);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorResponse> handleUnreadableBody(
            HttpMessageNotReadableException exception,
            HttpServletRequest request
    ) {
        return badRequest("Malformed request body", request);
    }

    private ResponseEntity<ApiErrorResponse> badRequest(
            String message,
            HttpServletRequest request
    ) {
        return ResponseEntity.badRequest().body(new ApiErrorResponse(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.name(),
                message,
                request.getRequestURI()
        ));
    }
}
