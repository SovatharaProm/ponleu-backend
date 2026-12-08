package com.ponleu.security;

import com.ponleu.entity.Task;
import com.ponleu.enums.Permission;
import com.ponleu.enums.TaskAction;
import com.ponleu.enums.TaskStatus;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class TaskActionPolicy {

    public List<TaskAction> allowed(CurrentUser user, Task task, boolean visitReady, boolean sendFailed) {
        Set<TaskAction> actions = EnumSet.noneOf(TaskAction.class);
        if (user.can(Permission.TASK_ASSIGN) && task.isOpen()) {
            actions.add(TaskAction.ASSIGN);
        }
        if (user.can(Permission.TASK_WORK) && user.id().equals(task.getAssignedOfficerId())) {
            actions.addAll(work(task.getStatus(), visitReady, sendFailed));
        }
        return List.copyOf(actions);
    }

    private static Set<TaskAction> work(TaskStatus status, boolean visitReady, boolean sendFailed) {
        Set<TaskAction> actions = EnumSet.noneOf(TaskAction.class);
        switch (status) {
            case PENDING -> actions.add(TaskAction.START);
            case IN_PROGRESS -> {
                actions.add(TaskAction.HOLD);
                if (visitReady) {
                    actions.add(TaskAction.COMPLETE);
                }
            }
            case ON_HOLD -> actions.add(TaskAction.RESUME);
            case COMPLETED -> {
                if (sendFailed) {
                    actions.add(TaskAction.RESEND_SUBMISSION);
                }
            }
        }
        if (status.isOpen()) {
            actions.addAll(EnumSet.of(TaskAction.EDIT_VISIT, TaskAction.CLOSE, TaskAction.HAND_BACK));
        }
        return actions;
    }
}
