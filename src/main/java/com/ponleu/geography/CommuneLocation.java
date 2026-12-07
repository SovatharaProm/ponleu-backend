package com.ponleu.geography;

public record CommuneLocation(Area province, Area district, Area commune) {

    public static CommuneLocation of(Commune commune) {
        District district = commune.getDistrict();
        return new CommuneLocation(district.getProvince().toArea(), district.toArea(), commune.toArea());
    }
}
