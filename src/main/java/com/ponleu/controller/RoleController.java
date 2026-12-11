package com.ponleu.controller;

import com.ponleu.dto.response.ApiResponse;
import com.ponleu.dto.response.RoleResponse;
import com.ponleu.security.CurrentUser;
import com.ponleu.service.UserManagementService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/roles")
public class RoleController {

    private final UserManagementService userManagement;

    public RoleController(UserManagementService userManagement) {
        this.userManagement = userManagement;
    }

    @GetMapping
    public ApiResponse<List<RoleResponse>> list(CurrentUser actor) {
        return ApiResponse.ok(userManagement.roles(actor));
    }
}
