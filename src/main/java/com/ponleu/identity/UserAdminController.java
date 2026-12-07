package com.ponleu.identity;

import com.ponleu.shared.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/admin")
public class UserAdminController {

    private final UserAdminService userAdmin;

    public UserAdminController(UserAdminService userAdmin) {
        this.userAdmin = userAdmin;
    }

    @PostMapping("/users")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<UserResponse> create(CurrentUser actor, @Valid @RequestBody AuthRequests.CreateUser request) {
        return ApiResponse.ok("USER_CREATED", "User created", userAdmin.create(actor, request));
    }

    @GetMapping("/users")
    public ApiResponse<List<UserResponse>> list(@RequestParam(required = false) Role role) {
        return ApiResponse.ok(userAdmin.list(role));
    }

    @GetMapping("/users/{userId}")
    public ApiResponse<UserDetailResponse> detail(@PathVariable Long userId) {
        return ApiResponse.ok(userAdmin.detail(userId));
    }

    @PatchMapping("/users/{userId}/status")
    public ApiResponse<UserDetailResponse> updateStatus(CurrentUser actor, @PathVariable Long userId,
                                                        @Valid @RequestBody AuthRequests.UpdateStatus request) {
        return ApiResponse.ok(userAdmin.updateStatus(actor, userId, request.active()));
    }

    @PostMapping("/users/{userId}/villages")
    public ApiResponse<UserDetailResponse> assignVillages(CurrentUser actor, @PathVariable Long userId,
                                                          @Valid @RequestBody AuthRequests.AssignVillages request) {
        return ApiResponse.ok("VILLAGES_ASSIGNED", "Villages assigned", userAdmin.assignVillages(actor, userId, request.villageIds()));
    }

    @PutMapping("/users/{userId}/villages")
    public ApiResponse<UserDetailResponse> replaceVillagesInCommune(CurrentUser actor, @PathVariable Long userId,
                                                                    @RequestParam @Pattern(regexp = "^[0-9]{6}$") String communeCode,
                                                                    @Valid @RequestBody AuthRequests.ReplaceVillages request) {
        return ApiResponse.ok("VILLAGES_REPLACED", "Villages in commune replaced",
                userAdmin.replaceVillagesInCommune(actor, userId, communeCode, request.villageIds()));
    }

    @DeleteMapping("/users/{userId}/villages/{villageId}")
    public ApiResponse<UserDetailResponse> revokeVillage(CurrentUser actor, @PathVariable Long userId, @PathVariable Long villageId) {
        return ApiResponse.ok("VILLAGE_REVOKED", "Village revoked", userAdmin.revokeVillage(actor, userId, villageId));
    }

    @PostMapping("/users/{userId}/communes")
    public ApiResponse<UserDetailResponse> assignCommunes(CurrentUser actor, @PathVariable Long userId,
                                                          @Valid @RequestBody AuthRequests.AssignCommunes request) {
        return ApiResponse.ok("VILLAGES_ASSIGNED", "Every village in the communes assigned",
                userAdmin.assignCommunes(actor, userId, request.communeCodes()));
    }

    @GetMapping("/village-assignments")
    public ApiResponse<List<VillageAssignmentResponse>> villageAssignments(@RequestParam @Pattern(regexp = "^[0-9]{6}$") String communeCode) {
        return ApiResponse.ok(userAdmin.assignmentsInCommune(communeCode));
    }
}
