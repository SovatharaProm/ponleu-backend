package com.ponleu.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

@Entity
@Table(name = "task_visits")
public class TaskVisit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "task_id", nullable = false, updatable = false)
    private Long taskId;

    @Column(name = "form_encrypted", nullable = false)
    private byte[] formEncrypted;

    @Column(name = "saved_by_id", nullable = false)
    private Long savedById;

    @Column(name = "saved_at", nullable = false)
    private OffsetDateTime savedAt;

    @Column(name = "submitted_at")
    private OffsetDateTime submittedAt;

    @Column(name = "photo_content_type")
    private String photoContentType;

    @Column(name = "photo_size_bytes")
    private Integer photoSizeBytes;

    @Column(name = "photo_sha256")
    private String photoSha256;

    @Column(name = "photo_encrypted")
    private byte[] photoEncrypted;

    protected TaskVisit() {
    }

    public TaskVisit(Long taskId) {
        this.taskId = taskId;
    }

    public void save(byte[] formEncrypted, Long savedById, OffsetDateTime at) {
        this.formEncrypted = formEncrypted;
        this.savedById = savedById;
        this.savedAt = at;
    }

    public void attachPhoto(String contentType, int sizeBytes, String sha256, byte[] encrypted) {
        this.photoContentType = contentType;
        this.photoSizeBytes = sizeBytes;
        this.photoSha256 = sha256;
        this.photoEncrypted = encrypted;
    }

    public void submit(OffsetDateTime at) {
        this.submittedAt = at;
    }

    public Long getTaskId() {
        return taskId;
    }

    public byte[] getFormEncrypted() {
        return formEncrypted;
    }

    public OffsetDateTime getSavedAt() {
        return savedAt;
    }

    public OffsetDateTime getSubmittedAt() {
        return submittedAt;
    }

    public boolean hasPhoto() {
        return photoEncrypted != null;
    }

    public String getPhotoContentType() {
        return photoContentType;
    }

    public byte[] getPhotoEncrypted() {
        return photoEncrypted;
    }
}
