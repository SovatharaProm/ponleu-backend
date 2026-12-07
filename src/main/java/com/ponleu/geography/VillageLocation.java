package com.ponleu.geography;

public record VillageLocation(Area province, Area district, Area commune, VillageArea village) {

    public static VillageLocation of(Village village) {
        Commune commune = village.getCommune();
        District district = commune.getDistrict();
        return new VillageLocation(district.getProvince().toArea(), district.toArea(), commune.toArea(), village.toArea());
    }
}
