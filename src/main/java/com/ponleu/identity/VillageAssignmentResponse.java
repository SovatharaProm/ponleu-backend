package com.ponleu.identity;

import com.ponleu.geography.VillageArea;
import java.util.List;

public record VillageAssignmentResponse(VillageArea village, List<OfficerSummary> officers) {
}
