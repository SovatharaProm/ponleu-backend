package com.ponleu.entity;

import com.ponleu.enums.TaskActivityAction;
import com.ponleu.enums.TaskStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import org.hibernate.annotations.Generated;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "task_activities")
public class TaskActivity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "task_id", nullable = false)
    private Long taskId;

    @Enumerated(EnumType.STRING)
    @Column(name = "action", nullable = false)
    private TaskActivityAction action;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status")
    private TaskStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status")
    private TaskStatus toStatus;

    @Column(name = "remarks")
    private String remarks;

    @Column(name = "performed_by_id")
    private Long performedById;

    @Generated
    @Column(name = "created_at", insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected TaskActivity() {
    }

    public TaskActivity(Long taskId, TaskActivityAction action, TaskStatus fromStatus, TaskStatus toStatus, String remarks, Long performedById) {
        this.taskId = taskId;
        this.action = action;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
        this.remarks = remarks;
        this.performedById = performedById;
    }

    public TaskActivityAction getAction() {
        return action;
    }

    public TaskStatus getFromStatus() {
        return fromStatus;
    }

    public TaskStatus getToStatus() {
        return toStatus;
    }

    public String getRemarks() {
        return remarks;
    }

    public Long getPerformedById() {
        return performedById;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
