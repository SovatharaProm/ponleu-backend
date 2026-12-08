package com.ponleu.service;

import com.ponleu.dto.request.AreaListQuery;
import com.ponleu.dto.response.Area;
import com.ponleu.dto.response.CommuneLocation;
import com.ponleu.entity.Commune;
import com.ponleu.entity.District;
import com.ponleu.entity.Province;
import com.ponleu.entity.Village;
import com.ponleu.enums.VillageValidationStatus;
import com.ponleu.repository.CommuneRepository;
import com.ponleu.repository.DistrictRepository;
import com.ponleu.repository.Filters;
import com.ponleu.repository.ProvinceRepository;
import com.ponleu.repository.VillageRepository;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.domain.Specification;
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

    public Page<Area> provinces(AreaListQuery query) {
        return provinces.findAll(query.pageable()).map(Province::toArea);
    }

    public Page<Area> districts(AreaListQuery query) {
        return districts.findAll(Filters.equal(query.provinceCode(), "province", "code"), query.pageable()).map(District::toArea);
    }

    public Page<Area> communes(AreaListQuery query) {
        return communesIn(query).map(Commune::toArea);
    }

    public Page<Commune> communesIn(AreaListQuery query) {
        return communes.findAll(Specification.allOf(Filters.equal(query.districtCode(), "district", "code"),
                Filters.equal(query.provinceCode(), "district", "province", "code")), query.pageable());
    }

    public Optional<Commune> commune(String communeCode) {
        return communeCode == null ? Optional.empty() : communes.findById(communeCode);
    }

    public Optional<Village> village(String villageCode, Commune commune) {
        if (villageCode == null || commune == null) {
            return Optional.empty();
        }
        return villages.findByCodeAndStatus(villageCode, VillageValidationStatus.VALID)
                .filter(village -> village.getCommune().getCode().equals(commune.getCode()));
    }

    public Set<String> existingCommunes(Collection<String> communeCodes) {
        if (communeCodes.isEmpty()) {
            return Set.of();
        }
        return Set.copyOf(communes.findExistingCodes(Set.copyOf(communeCodes)));
    }

    public List<CommuneLocation> locations(Collection<String> communeCodes) {
        if (communeCodes.isEmpty()) {
            return List.of();
        }
        return communes.findWithLocation(Set.copyOf(communeCodes)).stream().map(CommuneLocation::of).toList();
    }
}
