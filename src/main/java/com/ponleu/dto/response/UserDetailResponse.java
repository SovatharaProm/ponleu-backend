package com.ponleu.dto.response;

import com.ponleu.entity.UserAccount;
import com.ponleu.enums.Permission;
import java.util.List;

public record UserDetailResponse(UserResponse user, List<Permission> permissions, List<CommuneLocation> communes) {

    public static UserDetailResponse of(UserAccount account, List<CommuneLocation> communes) {
        return new UserDetailResponse(UserResponse.of(account), List.copyOf(account.getRole().permissions()), communes);
    }
}
