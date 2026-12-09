package com.redstack.bazaar.dto;

public class ApiErrorResponse {

    private final int status;
    private final String code;
    private final String message;
    private final String path;

    public ApiErrorResponse(int status, String code, String message, String path) {
        this.status = status;
        this.code = code;
        this.message = message;
        this.path = path;
    }

    public int getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }

    public String getPath() {
        return path;
    }
}