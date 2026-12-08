package com.ponleu.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

@Entity
@Table(name = "officer_communes")
public class OfficerCommune {

    @EmbeddedId
    private OfficerCommuneId id;

    @Column(name = "assigned_by_id", nullable = false, updatable = false)
    private Long assignedById;

    @Column(name = "assigned_at", insertable = false, updatable = false)
    private OffsetDateTime assignedAt;

    protected OfficerCommune() {
    }

    public OfficerCommune(Long officerId, String communeCode, Long assignedById) {
        this.id = new OfficerCommuneId(officerId, communeCode);
        this.assignedById = assignedById;
    }

    public OfficerCommuneId getId() {
        return id;
    }

    public String getCommuneCode() {
        return id.getCommuneCode();
    }
}
