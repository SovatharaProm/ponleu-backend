package com.ponleu.shared;

import org.springframework.http.HttpStatus;

public enum ErrorCode {
    VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "Request validation failed"),
    MALFORMED_REQUEST(HttpStatus.BAD_REQUEST, "Request body could not be read"),
    UNAUTHENTICATED(HttpStatus.UNAUTHORIZED, "Authentication is required"),
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "Invalid username or password"),
    INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "Refresh token is invalid, expired or revoked"),
    INVALID_SIGNATURE(HttpStatus.UNAUTHORIZED, "CamDX signature is missing, invalid or expired"),
    FORBIDDEN(HttpStatus.FORBIDDEN, "You do not have permission to perform this action"),
    ROLE_NOT_ALLOWED(HttpStatus.FORBIDDEN, "You cannot manage accounts with this role"),
    LOCATION_OUT_OF_SCOPE(HttpStatus.FORBIDDEN, "This location is not assigned to you"),
    NOT_FOUND(HttpStatus.NOT_FOUND, "Resource not found"),
    USER_NOT_FOUND(HttpStatus.NOT_FOUND, "User not found"),
    PROVINCE_NOT_FOUND(HttpStatus.NOT_FOUND, "Province not found"),
    DISTRICT_NOT_FOUND(HttpStatus.NOT_FOUND, "District not found"),
    COMMUNE_NOT_FOUND(HttpStatus.NOT_FOUND, "Commune not found"),
    VILLAGE_NOT_FOUND(HttpStatus.NOT_FOUND, "Village not found"),
    REFERRAL_NOT_FOUND(HttpStatus.NOT_FOUND, "Referral not found"),
    SOURCE_NOT_FOUND(HttpStatus.NOT_FOUND, "Data source not found"),
    JOB_NOT_FOUND(HttpStatus.NOT_FOUND, "Job not found"),
    USERNAME_TAKEN(HttpStatus.CONFLICT, "Username is already taken"),
    NOT_AN_OFFICER(HttpStatus.CONFLICT, "Villages can only be assigned to officers"),
    VILLAGE_OUTSIDE_COMMUNE(HttpStatus.BAD_REQUEST, "Every village must belong to the given commune"),
    PULL_NOT_SUPPORTED(HttpStatus.CONFLICT, "This data source does not support scheduled pull"),
    PUSH_NOT_SUPPORTED(HttpStatus.CONFLICT, "This data source does not accept CamDX push"),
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
