package com.ponleu.dto.response;

import java.util.List;

public record CommuneAssignmentResponse(Area commune, long openTasks, List<AssignedOfficer> officers) {
}
