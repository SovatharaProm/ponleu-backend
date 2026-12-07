package com.ponleu.identity;

import java.util.Set;

public record OfficerScope(Set<Long> villageIds, Set<String> communeCodes) {

    public boolean isEmpty() {
        return villageIds.isEmpty();
    }

    public boolean covers(String communeCode, Long villageId) {
        return villageId == null ? communeCodes.contains(communeCode) : villageIds.contains(villageId);
    }
}
