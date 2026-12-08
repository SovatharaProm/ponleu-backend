package com.ponleu.service;

import com.ponleu.entity.AccessAuditEntry;
import com.ponleu.enums.AuditAction;
import com.ponleu.enums.AuditOutcome;
import com.ponleu.enums.AuditResource;
import com.ponleu.repository.AccessAuditRepository;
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
        entries.save(new AccessAuditEntry(userId, action, resource, resourceId, communeCode, outcome));
    }
}
