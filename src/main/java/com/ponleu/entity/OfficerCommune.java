package com.ponleu.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import org.hibernate.annotations.DynamicUpdate;

@Entity
@DynamicUpdate
@Table(name = "officer_communes")
public class OfficerCommune {

    @EmbeddedId
    private OfficerCommuneId id;

    @Column(name = "assigned_by_id", nullable = false)
    private Long assignedById;

    @Column(name = "assigned_at", insertable = false)
    private OffsetDateTime assignedAt;

    @Column(name = "revoked_at")
    private OffsetDateTime revokedAt;

    @Column(name = "revoked_by_id")
    private Long revokedById;

    protected OfficerCommune() {
    }

    public OfficerCommune(Long officerId, String communeCode, Long assignedById) {
        this.id = new OfficerCommuneId(officerId, communeCode);
        this.assignedById = assignedById;
    }

    public void revoke(Long revokedById, OffsetDateTime at) {
        this.revokedAt = at;
        this.revokedById = revokedById;
    }

    public void restore(Long assignedById, OffsetDateTime at) {
        this.assignedById = assignedById;
        this.assignedAt = at;
        this.revokedAt = null;
        this.revokedById = null;
    }

    public boolean isRevoked() {
        return revokedAt != null;
    }

    public OfficerCommuneId getId() {
        return id;
    }

    public String getCommuneCode() {
        return id.getCommuneCode();
    }
}
