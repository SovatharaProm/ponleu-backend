package com.ponleu.dto.response;

import com.ponleu.dto.request.VisitForm;
import java.time.OffsetDateTime;
import java.util.List;

public record VisitResponse(VisitForm form, boolean householdFound, IdpoorStatusResponse idpoor, OffsetDateTime savedAt,
                            OffsetDateTime submittedAt, boolean hasPhoto, List<String> warnings) {
}
