package com.ponleu.dto.response;

import com.ponleu.entity.MlvtReturnee;
import com.ponleu.util.Masking;

public record RepresentativeSummary(String mlvtRecordId, String fullNameEn, String fullNameKh) {

    public static RepresentativeSummary of(MlvtReturnee returnee, boolean masked) {
        return new RepresentativeSummary(returnee.getRecordId(), Masking.maskNameUnless(!masked, returnee.getFullNameEn()),
                Masking.maskNameUnless(!masked, returnee.getFullNameKh()));
    }
}
