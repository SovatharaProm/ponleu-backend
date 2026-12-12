package com.ponleu.controller;

import com.ponleu.dto.response.OfficerStatsResponse;
import com.ponleu.security.CurrentUser;
import com.ponleu.dto.response.ApiResponse;
import com.ponleu.dto.response.DashboardResponse;
import com.ponleu.service.DashboardService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/dashboard")
public class DashboardController {

    private final DashboardService dashboard;

    public DashboardController(DashboardService dashboard) {
        this.dashboard = dashboard;
    }

    @GetMapping
    public ApiResponse<DashboardResponse> dashboard() {
        return ApiResponse.ok(dashboard.dashboard());
    }

    @GetMapping("/me")
    public ApiResponse<OfficerStatsResponse> mine(CurrentUser actor) {
        return ApiResponse.ok(dashboard.officer(actor.id()));
    }
}
