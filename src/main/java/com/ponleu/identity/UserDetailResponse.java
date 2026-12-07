package com.ponleu.identity;

import com.ponleu.geography.VillageLocation;
import java.util.List;

public record UserDetailResponse(UserResponse user, List<Permission> permissions, List<VillageLocation> villages) {

    public static UserDetailResponse of(UserAccount account, List<VillageLocation> villages) {
        return new UserDetailResponse(UserResponse.of(account), List.copyOf(account.getRole().permissions()), villages);
    }
}
