package com.ponleu.dto.response;

import com.ponleu.dto.request.HouseholdUpdate;

public record HouseholdLookupResponse(HouseholdUpdate household, String communeCode) {
}
