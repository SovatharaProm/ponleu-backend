package com.ponleu.entity;

import com.ponleu.enums.SourceCode;
import com.ponleu.enums.SubmissionStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

@Entity
@Table(name = "submissions")
public class Submission {

    private static final int MAX_ERROR_LENGTH = 2000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "task_id", nullable = false, updatable = false)
    private Long taskId;

    @Enumerated(EnumType.STRING)
    @Column(name = "target", nullable = false, updatable = false)
    private SourceCode target;

    @Column(name = "transaction_id", nullable = false, updatable = false)
    private String transactionId;

    @Column(name = "payload_encrypted", nullable = false)
    private byte[] payloadEncrypted;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private SubmissionStatus status;

    @Column(name = "last_error")
    private String lastError;

    @Column(name = "response_summary")
    private String responseSummary;

    @Column(name = "sent_at")
    private OffsetDateTime sentAt;

    protected Submission() {
    }

    public Submission(Long taskId, SourceCode target, String transactionId, byte[] payloadEncrypted) {
        this.taskId = taskId;
        this.target = target;
        this.transactionId = transactionId;
        this.payloadEncrypted = payloadEncrypted;
        this.status = SubmissionStatus.PENDING;
    }

    public void markSent(String summary, OffsetDateTime at) {
        this.status = SubmissionStatus.SENT;
        this.responseSummary = summary;
        this.lastError = null;
        this.sentAt = at;
    }

    public void recordError(String error) {
        this.lastError = error.length() <= MAX_ERROR_LENGTH ? error : error.substring(0, MAX_ERROR_LENGTH);
    }

    public void markFailed() {
        this.status = SubmissionStatus.FAILED;
    }

    public void requeue() {
        this.status = SubmissionStatus.PENDING;
        this.lastError = null;
    }

    public Long getId() {
        return id;
    }

    public Long getTaskId() {
        return taskId;
    }

    public SourceCode getTarget() {
        return target;
    }

    public String getTransactionId() {
        return transactionId;
    }

    public byte[] getPayloadEncrypted() {
        return payloadEncrypted;
    }

    public SubmissionStatus getStatus() {
        return status;
    }

    public String getLastError() {
        return lastError;
    }

    public String getResponseSummary() {
        return responseSummary;
    }

    public OffsetDateTime getSentAt() {
        return sentAt;
    }
}
