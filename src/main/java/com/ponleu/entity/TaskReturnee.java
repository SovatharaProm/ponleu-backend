package com.ponleu.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

@Entity
@Table(name = "task_returnees")
public class TaskReturnee {

    @EmbeddedId
    private TaskReturneeId id;

    @Column(name = "linked_at", insertable = false, updatable = false)
    private OffsetDateTime linkedAt;

    protected TaskReturnee() {
    }

    public TaskReturnee(Long taskId, Long returneeId) {
        this.id = new TaskReturneeId(taskId, returneeId);
    }

    public TaskReturneeId getId() {
        return id;
    }
}
