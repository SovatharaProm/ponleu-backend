package com.ponleu.exception;

import org.springframework.http.HttpStatus;

public enum ErrorCode {
    VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "Request validation failed"),
    MALFORMED_REQUEST(HttpStatus.BAD_REQUEST, "Request body could not be read"),
    UNAUTHENTICATED(HttpStatus.UNAUTHORIZED, "Authentication is required"),
    PUSH_UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "Unknown CamDX client, or the signature or timestamp is invalid"),
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "Invalid username or password"),
    INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "Refresh token is invalid, expired or revoked"),
    FORBIDDEN(HttpStatus.FORBIDDEN, "You do not have permission to perform this action"),
    ROLE_NOT_ALLOWED(HttpStatus.FORBIDDEN, "You cannot manage accounts with this role"),
    PASSWORD_CHANGE_REQUIRED(HttpStatus.FORBIDDEN, "Change your temporary password before continuing"),
    CURRENT_PASSWORD_INCORRECT(HttpStatus.BAD_REQUEST, "The current password is not correct"),
    PASSWORD_UNCHANGED(HttpStatus.BAD_REQUEST, "Choose a password different from the current one"),
    NOT_FOUND(HttpStatus.NOT_FOUND, "Resource not found"),
    USER_NOT_FOUND(HttpStatus.NOT_FOUND, "User not found"),
    COMMUNE_NOT_FOUND(HttpStatus.NOT_FOUND, "Commune not found"),
    TASK_NOT_FOUND(HttpStatus.NOT_FOUND, "Task not found"),
    DOCUMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "Document not found"),
    SOURCE_NOT_FOUND(HttpStatus.NOT_FOUND, "Data source not found"),
    JOB_NOT_FOUND(HttpStatus.NOT_FOUND, "Job not found"),
    SOURCE_DISABLED(HttpStatus.CONFLICT, "This data source is disabled"),
    USERNAME_TAKEN(HttpStatus.CONFLICT, "Username is already taken"),
    EMAIL_TAKEN(HttpStatus.CONFLICT, "Email is already used by another account"),
    USER_ALREADY_SUSPENDED(HttpStatus.CONFLICT, "The user is already suspended"),
    USER_NOT_SUSPENDED(HttpStatus.CONFLICT, "The user is not suspended"),
    ACCOUNT_SUSPENDED(HttpStatus.FORBIDDEN, "This account is suspended; ask an administrator to restore it"),
    OFFICER_HAS_OPEN_TASKS(HttpStatus.CONFLICT, "The officer still has open tasks; finish or hand them over first"),
    NOT_AN_OFFICER(HttpStatus.CONFLICT, "Communes and tasks can only be assigned to active officers"),
    OFFICER_NOT_IN_COMMUNE(HttpStatus.CONFLICT, "The officer does not cover the task's commune"),
    TRANSFER_TO_SAME_OFFICER(HttpStatus.CONFLICT, "Choose another officer to take over"),
    TASK_COMPLETED(HttpStatus.CONFLICT, "The task is already completed"),
    NOT_YOUR_TASK(HttpStatus.FORBIDDEN, "Only the officer assigned to this task can do this"),
    INVALID_TRANSITION(HttpStatus.CONFLICT, "This action is not possible in the task's current status"),
    VISIT_FORM_REQUIRED(HttpStatus.CONFLICT, "Save the visit form before completing"),
    VISIT_PHOTO_REQUIRED(HttpStatus.CONFLICT, "Upload the visit photo before completing"),
    INVALID_PHOTO(HttpStatus.BAD_REQUEST, "The visit photo must be a JPEG or PNG image of at most 5 MB"),
    DUPLICATE_TASK_NOT_FOUND(HttpStatus.NOT_FOUND, "The task this one duplicates was not found"),
    SUBMISSION_NOT_FOUND(HttpStatus.NOT_FOUND, "Submission not found"),
    SUBMISSION_NOT_FAILED(HttpStatus.CONFLICT, "Only a failed submission can be sent again"),
    SENDING_TURNED_OFF(HttpStatus.CONFLICT, "Sending to ministries is turned off on this server"),
    JOB_NOT_FAILED(HttpStatus.CONFLICT, "Only failed jobs can be retried"),
    DATA_CONFLICT(HttpStatus.CONFLICT, "The change conflicts with existing data"),
    EVENT_TYPE_NOT_HANDLED(HttpStatus.UNPROCESSABLE_CONTENT, "PONLEU only handles JOB_LOSS shock events"),
    IDPOOR_REFERRAL_NOT_ALLOWED(HttpStatus.CONFLICT, "IDPoor already registered or is assessing this household; no referral is needed"),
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
