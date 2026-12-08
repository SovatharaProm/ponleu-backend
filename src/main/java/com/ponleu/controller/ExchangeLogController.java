package com.ponleu.controller;

import com.ponleu.dto.response.ApiResponse;
import com.ponleu.dto.response.ExchangeLogResponse;
import com.ponleu.service.ExchangeLogService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/admin/exchange-logs")
public class ExchangeLogController {

    private final ExchangeLogService exchangeLogs;

    public ExchangeLogController(ExchangeLogService exchangeLogs) {
        this.exchangeLogs = exchangeLogs;
    }

    @GetMapping
    public ApiResponse<List<ExchangeLogResponse>> recent(@RequestParam(defaultValue = "100") @Min(1) @Max(500) int limit) {
        return ApiResponse.ok(exchangeLogs.recent(limit));
    }
}
