package com.ponleu.dto.response;

import com.ponleu.entity.Commune;
import com.ponleu.entity.District;

public record CommuneLocation(Area province, Area district, Area commune) {

    public static CommuneLocation of(Commune commune) {
        District district = commune.getDistrict();
        return new CommuneLocation(district.getProvince().toArea(), district.toArea(), commune.toArea());
    }
}
