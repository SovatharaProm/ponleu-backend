package com.ponleu.model;

import com.ponleu.entity.IdpoorHousehold;
import com.ponleu.enums.MatchResult;
import java.util.List;

public record MatchOutcome(MatchResult result, IdpoorHousehold household, List<String> differingFields) {

    public static MatchOutcome notChecked() {
        return new MatchOutcome(MatchResult.NOT_CHECKED, null, List.of());
    }

    public static MatchOutcome noIdpoorData() {
        return new MatchOutcome(MatchResult.NO_IDPOOR_DATA, null, List.of());
    }
}
