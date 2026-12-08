package com.ponleu.model;

import java.util.Set;

public record OfficerScope(Long officerId, Set<String> communeCodes) {

    public boolean covers(String communeCode, Long assignedOfficerId) {
        return officerId.equals(assignedOfficerId) || communeCode != null && communeCodes.contains(communeCode);
    }
}
