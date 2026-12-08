package com.ponleu.controller;

import com.ponleu.dto.request.ExchangeLogListQuery;
import com.ponleu.dto.response.ApiResponse;
import com.ponleu.dto.response.ExchangeLogResponse;
import com.ponleu.model.ListQuery;
import com.ponleu.service.ExchangeLogService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/exchange-logs")
public class ExchangeLogController {

    private final ExchangeLogService exchangeLogs;

    public ExchangeLogController(ExchangeLogService exchangeLogs) {
        this.exchangeLogs = exchangeLogs;
    }

    @GetMapping
    public ApiResponse<List<ExchangeLogResponse>> list(ListQuery query) {
        return ApiResponse.page(exchangeLogs.list(ExchangeLogListQuery.from(query)), query);
    }
}
