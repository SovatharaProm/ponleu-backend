package com.ponleu.audit;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccessAuditLog {

    private final AccessAuditRepository entries;

    public AccessAuditLog(AccessAuditRepository entries) {
        this.entries = entries;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(Long userId, AuditAction action, AuditResource resource, String resourceId, String communeCode, AuditOutcome outcome) {
        entries.save(new AccessAuditEntry(userId, action, resource, resourceId, communeCode, null, outcome));
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordVillage(Long userId, AuditAction action, String officerId, String communeCode, Long villageId, AuditOutcome outcome) {
        entries.save(new AccessAuditEntry(userId, action, AuditResource.VILLAGE_ASSIGNMENT, officerId, communeCode, villageId, outcome));
    }
}
