package com.ponleu.identity;

import com.ponleu.geography.GeographyService;
import com.ponleu.geography.VillageLocation;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class OfficerScopeService {

    private final OfficerVillageRepository officerVillages;
    private final GeographyService geography;

    public OfficerScopeService(OfficerVillageRepository officerVillages, GeographyService geography) {
        this.officerVillages = officerVillages;
        this.geography = geography;
    }

    public OfficerScope scope(Long officerId) {
        List<OfficerVillage> assignments = officerVillages.findByOfficer(officerId);
        return new OfficerScope(
                assignments.stream().map(assignment -> assignment.getId().getVillageId()).collect(Collectors.toUnmodifiableSet()),
                assignments.stream().map(OfficerVillage::getCommuneCode).collect(Collectors.toUnmodifiableSet()));
    }

    public List<VillageLocation> locations(Long officerId) {
        Set<Long> villageIds = scope(officerId).villageIds();
        return geography.villageLocations(villageIds);
    }
}
