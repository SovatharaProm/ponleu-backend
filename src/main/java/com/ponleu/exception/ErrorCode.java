package com.ponleu.exception;

import org.springframework.http.HttpStatus;

public enum ErrorCode {
    VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "Request validation failed"),
    MALFORMED_REQUEST(HttpStatus.BAD_REQUEST, "Request body could not be read"),
    TOO_MANY_RECORDS(HttpStatus.BAD_REQUEST, "The push holds more records than allowed"),
    UNAUTHENTICATED(HttpStatus.UNAUTHORIZED, "Authentication is required"),
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "Invalid username or password"),
    INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "Refresh token is invalid, expired or revoked"),
    INVALID_SIGNATURE(HttpStatus.UNAUTHORIZED, "CamDX signature is missing, invalid or expired"),
    FORBIDDEN(HttpStatus.FORBIDDEN, "You do not have permission to perform this action"),
    ROLE_NOT_ALLOWED(HttpStatus.FORBIDDEN, "You cannot manage accounts with this role"),
    NOT_FOUND(HttpStatus.NOT_FOUND, "Resource not found"),
    USER_NOT_FOUND(HttpStatus.NOT_FOUND, "User not found"),
    PROVINCE_NOT_FOUND(HttpStatus.NOT_FOUND, "Province not found"),
    DISTRICT_NOT_FOUND(HttpStatus.NOT_FOUND, "District not found"),
    COMMUNE_NOT_FOUND(HttpStatus.NOT_FOUND, "Commune not found"),
    TASK_NOT_FOUND(HttpStatus.NOT_FOUND, "Task not found"),
    DOCUMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "Document not found"),
    SOURCE_NOT_FOUND(HttpStatus.NOT_FOUND, "Data source not found"),
    JOB_NOT_FOUND(HttpStatus.NOT_FOUND, "Job not found"),
    SOURCE_DISABLED(HttpStatus.CONFLICT, "This data source is disabled"),
    USERNAME_TAKEN(HttpStatus.CONFLICT, "Username is already taken"),
    NOT_AN_OFFICER(HttpStatus.CONFLICT, "Communes and tasks can only be assigned to active officers"),
    OFFICER_NOT_IN_COMMUNE(HttpStatus.CONFLICT, "The officer does not cover the task's commune"),
    TASK_COMPLETED(HttpStatus.CONFLICT, "The task is already completed"),
    JOB_NOT_FAILED(HttpStatus.CONFLICT, "Only failed jobs can be retried"),
    DATA_CONFLICT(HttpStatus.CONFLICT, "The change conflicts with existing data"),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected server error");

    private final HttpStatus status;
    private final String defaultMessage;

    ErrorCode(HttpStatus status, String defaultMessage) {
        this.status = status;
        this.defaultMessage = defaultMessage;
    }

    public HttpStatus status() {
        return status;
    }

    public String defaultMessage() {
        return defaultMessage;
    }
}
