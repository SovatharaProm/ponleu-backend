package com.ponleu.model;

import com.ponleu.entity.IdpoorHousehold;
import com.ponleu.enums.MatchResult;
import java.util.List;

public record MatchOutcome(MatchResult result, IdpoorHousehold household, List<String> differingFields) {

    public static MatchOutcome notChecked() {
        return new MatchOutcome(MatchResult.NOT_CHECKED, null, List.of());
    }

    public static MatchOutcome notInIdpoor() {
        return new MatchOutcome(MatchResult.NOT_IN_IDPOOR, null, List.of());
    }
}
