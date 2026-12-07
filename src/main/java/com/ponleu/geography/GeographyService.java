package com.ponleu.geography;

import com.ponleu.shared.ApiException;
import com.ponleu.shared.ErrorCode;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class GeographyService {

    private final ProvinceRepository provinces;
    private final DistrictRepository districts;
    private final CommuneRepository communes;
    private final VillageRepository villages;

    public GeographyService(ProvinceRepository provinces, DistrictRepository districts, CommuneRepository communes,
                            VillageRepository villages) {
        this.provinces = provinces;
        this.districts = districts;
        this.communes = communes;
        this.villages = villages;
    }

    public List<Area> provinces() {
        return provinces.findAllByOrderByCode().stream().map(Province::toArea).toList();
    }

    public List<Area> districts(String provinceCode) {
        if (!provinces.existsById(provinceCode)) {
            throw new ApiException(ErrorCode.PROVINCE_NOT_FOUND);
        }
        return districts.findByProvinceCodeOrderByCode(provinceCode).stream().map(District::toArea).toList();
    }

    public List<Area> communes(String districtCode) {
        requireDistrict(districtCode);
        return communes.findByDistrictCodeOrderByCode(districtCode).stream().map(Commune::toArea).toList();
    }

    public List<VillageArea> villages(String communeCode) {
        if (!communes.existsById(communeCode)) {
            throw new ApiException(ErrorCode.COMMUNE_NOT_FOUND);
        }
        return villages.findInCommune(communeCode).stream().map(Village::toArea).toList();
    }

    public Map<String, VillageRef> validVillagesByCode(Collection<String> villageCodes) {
        if (villageCodes.isEmpty()) {
            return Map.of();
        }
        return villages.findRefsByCodes(Set.copyOf(villageCodes), VillageValidationStatus.VALID).stream()
                .collect(Collectors.toMap(VillageRef::code, Function.identity()));
    }

    public Map<Long, String> communesOfVillages(Collection<Long> villageIds) {
        if (villageIds.isEmpty()) {
            return Map.of();
        }
        return villages.findRefsByIds(Set.copyOf(villageIds)).stream().collect(Collectors.toMap(VillageRef::id, VillageRef::communeCode));
    }

    public List<Long> villageIdsInCommunes(Collection<String> communeCodes) {
        if (communeCodes.isEmpty()) {
            return List.of();
        }
        return villages.findIdsInCommunes(Set.copyOf(communeCodes));
    }

    public List<VillageLocation> villageLocations(Collection<Long> villageIds) {
        if (villageIds.isEmpty()) {
            return List.of();
        }
        return villages.findWithLocation(Set.copyOf(villageIds)).stream().map(VillageLocation::of).toList();
    }

    public void requireDistrict(String districtCode) {
        if (!districts.existsById(districtCode)) {
            throw new ApiException(ErrorCode.DISTRICT_NOT_FOUND);
        }
    }

    public Set<String> existingCommunes(Collection<String> communeCodes) {
        if (communeCodes.isEmpty()) {
            return Set.of();
        }
        return new HashSet<>(communes.findExistingCodes(Set.copyOf(communeCodes)));
    }

    public List<CommuneLocation> locations(Collection<String> communeCodes) {
        if (communeCodes.isEmpty()) {
            return List.of();
        }
        return communes.findWithLocation(Set.copyOf(communeCodes)).stream().map(CommuneLocation::of).toList();
    }
}
