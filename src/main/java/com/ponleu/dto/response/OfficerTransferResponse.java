package com.ponleu.dto.response;

import com.ponleu.entity.UserAccount;
import java.util.List;

public record OfficerTransferResponse(UserResponse from, UserResponse to, List<String> communeCodes, int tasksTransferred) {

    public static OfficerTransferResponse of(UserAccount from, UserAccount to, List<String> communeCodes, int tasksTransferred) {
        return new OfficerTransferResponse(UserResponse.of(from), UserResponse.of(to), communeCodes, tasksTransferred);
    }
}
