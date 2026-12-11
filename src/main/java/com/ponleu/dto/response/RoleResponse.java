package com.ponleu.dto.response;

import com.ponleu.enums.Permission;
import com.ponleu.enums.Role;
import java.util.List;

public record RoleResponse(Role role, List<Permission> permissions, boolean assignable) {

    public static RoleResponse of(Role role, Role actorRole) {
        return new RoleResponse(role, role.permissions().stream().sorted().toList(), actorRole.canManage(role));
    }
}
