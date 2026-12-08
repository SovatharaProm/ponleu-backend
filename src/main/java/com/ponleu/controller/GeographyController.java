package com.ponleu.controller;

import com.ponleu.dto.request.AreaListQuery;
import com.ponleu.dto.response.ApiResponse;
import com.ponleu.dto.response.Area;
import com.ponleu.model.ListQuery;
import com.ponleu.service.GeographyService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class GeographyController {

    private final GeographyService geography;

    public GeographyController(GeographyService geography) {
        this.geography = geography;
    }

    @GetMapping("/provinces")
    public ApiResponse<List<Area>> provinces(ListQuery query) {
        return ApiResponse.page(geography.provinces(AreaListQuery.provinces(query)), query);
    }

    @GetMapping("/districts")
    public ApiResponse<List<Area>> districts(ListQuery query) {
        return ApiResponse.page(geography.districts(AreaListQuery.districts(query)), query);
    }

    @GetMapping("/communes")
    public ApiResponse<List<Area>> communes(ListQuery query) {
        return ApiResponse.page(geography.communes(AreaListQuery.communes(query)), query);
    }
}
