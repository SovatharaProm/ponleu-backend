package com.ponleu.dto.response;

public record UserStatusChangeResponse(UserDetailResponse user, int tasksReassigned, int tasksWaiting, int tasksPickedUp) {

    public static UserStatusChangeResponse suspended(UserDetailResponse user, int tasksReassigned, int tasksWaiting) {
        return new UserStatusChangeResponse(user, tasksReassigned, tasksWaiting, 0);
    }

    public static UserStatusChangeResponse unsuspended(UserDetailResponse user, int tasksPickedUp) {
        return new UserStatusChangeResponse(user, 0, 0, tasksPickedUp);
    }
}
