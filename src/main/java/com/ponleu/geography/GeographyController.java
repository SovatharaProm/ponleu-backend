package com.ponleu.geography;

import com.ponleu.shared.ApiResponse;
import jakarta.validation.constraints.Pattern;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/geography")
public class GeographyController {

    private final GeographyService geography;

    public GeographyController(GeographyService geography) {
        this.geography = geography;
    }

    @GetMapping("/provinces")
    public ApiResponse<List<Area>> provinces() {
        return ApiResponse.ok(geography.provinces());
    }

    @GetMapping("/provinces/{provinceCode}/districts")
    public ApiResponse<List<Area>> districts(@PathVariable @Pattern(regexp = "^[0-9]{2}$") String provinceCode) {
        return ApiResponse.ok(geography.districts(provinceCode));
    }

    @GetMapping("/communes/{communeCode}/villages")
    public ApiResponse<List<VillageArea>> villages(@PathVariable @Pattern(regexp = "^[0-9]{6}$") String communeCode) {
        return ApiResponse.ok(geography.villages(communeCode));
    }

    @GetMapping("/districts/{districtCode}/communes")
    public ApiResponse<List<Area>> communes(@PathVariable @Pattern(regexp = "^[0-9]{4}$") String districtCode) {
        return ApiResponse.ok(geography.communes(districtCode));
    }
}
