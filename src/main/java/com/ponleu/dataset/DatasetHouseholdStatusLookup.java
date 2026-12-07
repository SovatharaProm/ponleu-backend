package com.ponleu.dataset;

import com.ponleu.integration.Received;
import com.ponleu.source.SourceSystem;
import com.ponleu.verification.HouseholdStatusLookup;
import com.ponleu.verification.HouseholdStatusResponse;

public class DatasetHouseholdStatusLookup implements HouseholdStatusLookup {

    private final IdpoorHouseholdStatusRepository statuses;

    public DatasetHouseholdStatusLookup(IdpoorHouseholdStatusRepository statuses) {
        this.statuses = statuses;
    }

    @Override
    public Received<HouseholdStatusResponse> lookup(SourceSystem idpoor, Long eventId, String personId) {
        HouseholdStatusResponse status = statuses.findById(personId)
                .map(IdpoorHouseholdStatus::toResponse)
                .orElseGet(() -> HouseholdStatusResponse.notMatched(personId));
        return new Received<>(DatasetTransactionIds.next(), status);
    }
}
