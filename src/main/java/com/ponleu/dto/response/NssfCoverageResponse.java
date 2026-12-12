package com.ponleu.dto.response;

import com.ponleu.entity.ShockEvent;
import com.ponleu.enums.CoverageStatus;
import java.time.LocalDate;

public record NssfCoverageResponse(CoverageStatus status, LocalDate assessedOn, LocalDate validUntil, String basis, String reference) {

    public static NssfCoverageResponse of(ShockEvent event) {
        if (event.getNssfStatus() == null && event.getNssfRecordRef() == null) {
            return null;
        }
        return new NssfCoverageResponse(event.getNssfStatus(), event.getNssfAssessedOn(), event.getNssfValidUntil(), event.getNssfBasis(),
                event.getNssfRecordRef());
    }
}
