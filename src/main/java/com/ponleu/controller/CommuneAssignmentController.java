package com.ponleu.controller;

import com.ponleu.dto.request.AreaListQuery;
import com.ponleu.dto.request.AssignCommunesRequest;
import com.ponleu.dto.request.TransferOfficerRequest;
import com.ponleu.dto.response.ApiResponse;
import com.ponleu.dto.response.CommuneAssignmentResponse;
import com.ponleu.dto.response.OfficerTransferResponse;
import com.ponleu.dto.response.UserDetailResponse;
import com.ponleu.model.ListQuery;
import com.ponleu.security.CurrentUser;
import com.ponleu.service.CommuneAssignmentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import java.util.List;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class CommuneAssignmentController {

    private final CommuneAssignmentService communeAssignment;

    public CommuneAssignmentController(CommuneAssignmentService communeAssignment) {
        this.communeAssignment = communeAssignment;
    }

    @GetMapping("/commune-assignments")
    public ApiResponse<List<CommuneAssignmentResponse>> overview(ListQuery query) {
        return ApiResponse.page(communeAssignment.overview(AreaListQuery.communes(query)), query);
    }

    @PutMapping("/users/{userId}/communes")
    public ApiResponse<UserDetailResponse> replace(CurrentUser actor, @PathVariable Long userId, @Valid @RequestBody AssignCommunesRequest request) {
        return ApiResponse.ok("COMMUNES_REPLACED", "Communes replaced", communeAssignment.replace(actor, userId, request.communeCodes()));
    }

    @PostMapping("/users/{userId}/communes")
    public ApiResponse<UserDetailResponse> add(CurrentUser actor, @PathVariable Long userId, @Valid @RequestBody AssignCommunesRequest request) {
        return ApiResponse.ok("COMMUNES_ASSIGNED", "Communes assigned", communeAssignment.add(actor, userId, request.communeCodes()));
    }

    @PostMapping("/users/{userId}/transfer")
    public ApiResponse<OfficerTransferResponse> transfer(CurrentUser actor, @PathVariable Long userId, @Valid @RequestBody TransferOfficerRequest request) {
        return ApiResponse.ok("OFFICER_TRANSFERRED", "Communes and open tasks handed over", communeAssignment.transfer(actor, userId, request.toOfficerId()));
    }

    @DeleteMapping("/users/{userId}/communes/{communeCode}")
    public ApiResponse<UserDetailResponse> revoke(CurrentUser actor, @PathVariable Long userId,
                                                  @PathVariable @Pattern(regexp = "^[0-9]{6}$") String communeCode) {
        return ApiResponse.ok("COMMUNE_REVOKED", "Commune revoked", communeAssignment.revoke(actor, userId, communeCode));
    }
}
