package com.ponleu.verification;

import com.ponleu.integration.Received;
import com.ponleu.source.SourceSystem;

public interface HouseholdStatusLookup {

    String SERVICE = "idpoor.household-status";

    Received<HouseholdStatusResponse> lookup(SourceSystem idpoor, Long eventId, String personId);
}
