package com.ponleu.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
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

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "photo_image_id")
    private Image photo;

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

    public void attachPhoto(Image photo) {
        this.photo = photo;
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
        return photo != null;
    }

    public Image getPhoto() {
        return photo;
    }
}
