package com.ponleu.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class TaskReturneeId implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Column(name = "task_id")
    private Long taskId;

    @Column(name = "mlvt_returnee_id")
    private Long returneeId;

    protected TaskReturneeId() {
    }

    public TaskReturneeId(Long taskId, Long returneeId) {
        this.taskId = taskId;
        this.returneeId = returneeId;
    }

    public Long getTaskId() {
        return taskId;
    }

    public Long getReturneeId() {
        return returneeId;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof TaskReturneeId that && Objects.equals(taskId, that.taskId) && Objects.equals(returneeId, that.returneeId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(taskId, returneeId);
    }
}
