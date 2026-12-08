package com.ponleu.service;

import com.ponleu.dto.response.CommuneLocation;
import com.ponleu.model.OfficerScope;
import com.ponleu.repository.OfficerCommuneRepository;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class OfficerScopeService {

    private final OfficerCommuneRepository officerCommunes;
    private final GeographyService geography;

    public OfficerScopeService(OfficerCommuneRepository officerCommunes, GeographyService geography) {
        this.officerCommunes = officerCommunes;
        this.geography = geography;
    }

    public OfficerScope scope(Long officerId) {
        return new OfficerScope(officerId, Set.copyOf(officerCommunes.findCommuneCodes(officerId)));
    }

    public List<CommuneLocation> communes(Long officerId) {
        return geography.locations(officerCommunes.findCommuneCodes(officerId));
    }
}
