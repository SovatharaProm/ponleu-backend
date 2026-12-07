package com.ponleu.verification;

import com.ponleu.integration.CamdxGateway;
import com.ponleu.integration.CamdxProperties;
import com.ponleu.integration.Received;
import com.ponleu.source.SourceSystem;

public class CamdxHouseholdStatusLookup implements HouseholdStatusLookup {

    private final CamdxGateway gateway;
    private final CamdxProperties properties;

    public CamdxHouseholdStatusLookup(CamdxGateway gateway, CamdxProperties properties) {
        this.gateway = gateway;
        this.properties = properties;
    }

    @Override
    public Received<HouseholdStatusResponse> lookup(SourceSystem idpoor, Long eventId, String personId) {
        return gateway.get(idpoor, eventId, SERVICE,
                uri -> uri.path(properties.idpoorStatusPath()).queryParam("personId", personId).build(),
                HouseholdStatusResponse.class, status -> 1);
    }
}
