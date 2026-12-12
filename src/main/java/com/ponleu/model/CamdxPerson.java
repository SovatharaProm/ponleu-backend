package com.ponleu.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.ponleu.enums.IdentityStatus;
import com.ponleu.util.Enums;
import java.time.LocalDate;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CamdxPerson(
        String id,
        @JsonProperty("full_name") String fullName,
        @JsonProperty("full_name_kh") String fullNameKh,
        LocalDate dob,
        String gender,
        @JsonProperty("identity_status") String identityStatus,
        @JsonProperty("assigned_identity_ref") String assignedIdentityRef) {

    public boolean isVerified() {
        return Enums.parse(IdentityStatus.class, identityStatus).filter(status -> status == IdentityStatus.VERIFIED).isPresent();
    }
}
