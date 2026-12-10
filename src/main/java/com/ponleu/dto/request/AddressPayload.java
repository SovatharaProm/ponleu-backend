package com.ponleu.dto.request;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AddressPayload(
        @Size(max = 500) String line1,
        @Pattern(regexp = "^[0-9]{2}$") String provinceCode,
        @Pattern(regexp = "^[0-9]{4}$") String districtCode,
        @Pattern(regexp = "^[0-9]{6}$") String communeCode,
        @Pattern(regexp = "^[0-9]{8}$") String villageCode) {
}
