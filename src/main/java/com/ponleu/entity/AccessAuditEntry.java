package com.ponleu.entity;

import com.ponleu.enums.AuditAction;
import com.ponleu.enums.AuditOutcome;
import com.ponleu.enums.AuditResource;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "access_audit_logs")
public class AccessAuditEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "user_id")
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "action", nullable = false)
    private AuditAction action;

    @Enumerated(EnumType.STRING)
    @Column(name = "resource_type", nullable = false)
    private AuditResource resource;

    @Column(name = "resource_id")
    private String resourceId;

    @Column(name = "commune_code")
    private String communeCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "outcome", nullable = false)
    private AuditOutcome outcome;

    protected AccessAuditEntry() {
    }

    public AccessAuditEntry(Long userId, AuditAction action, AuditResource resource, String resourceId, String communeCode, AuditOutcome outcome) {
        this.userId = userId;
        this.action = action;
        this.resource = resource;
        this.resourceId = resourceId;
        this.communeCode = communeCode;
        this.outcome = outcome;
    }
}
