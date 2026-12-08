package com.ponleu.service;

import com.ponleu.entity.Task;
import com.ponleu.entity.TaskActivity;
import com.ponleu.enums.TaskActivityAction;
import com.ponleu.enums.TaskStatus;
import com.ponleu.repository.TaskActivityRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class TaskActivityLog {

    private final TaskActivityRepository activities;

    public TaskActivityLog(TaskActivityRepository activities) {
        this.activities = activities;
    }

    public void record(Task task, TaskActivityAction action, String remarks, Long performedById) {
        activities.save(new TaskActivity(task.getId(), action, null, null, remarks, performedById));
    }

    public void statusChanged(Task task, TaskStatus from, String remarks, Long performedById) {
        activities.save(new TaskActivity(task.getId(), TaskActivityAction.STATUS_CHANGED, from, task.getStatus(), remarks, performedById));
    }
}
