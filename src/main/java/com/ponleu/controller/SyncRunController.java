package com.ponleu.controller;

import com.ponleu.dto.request.SyncRunListQuery;
import com.ponleu.dto.response.ApiResponse;
import com.ponleu.dto.response.SyncRunResponse;
import com.ponleu.dto.response.SyncStatusResponse;
import com.ponleu.model.ListQuery;
import com.ponleu.security.CurrentUser;
import com.ponleu.service.CamdxSyncService;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/sync-runs")
public class SyncRunController {

    private final CamdxSyncService sync;

    public SyncRunController(CamdxSyncService sync) {
        this.sync = sync;
    }

    @GetMapping
    public ApiResponse<List<SyncRunResponse>> list(ListQuery query) {
        return ApiResponse.page(sync.list(SyncRunListQuery.from(query)), query);
    }

    @GetMapping("/status")
    public ApiResponse<SyncStatusResponse> status() {
        return ApiResponse.ok(sync.status());
    }

    @GetMapping("/{runId}")
    public ApiResponse<SyncRunResponse> detail(@PathVariable Long runId) {
        return ApiResponse.ok(sync.get(runId));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ApiResponse<SyncRunResponse> start(CurrentUser actor) {
        return ApiResponse.ok("SYNC_STARTED", "Reading job-loss events from CamDX", sync.start(actor.id()));
    }
}
