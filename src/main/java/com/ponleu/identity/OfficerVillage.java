package com.ponleu.identity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "officer_villages")
public class OfficerVillage {

    @EmbeddedId
    private OfficerVillageId id;

    @Column(name = "commune_code", nullable = false, updatable = false)
    private String communeCode;

    @Column(name = "assigned_by", nullable = false)
    private Long assignedBy;

    protected OfficerVillage() {
    }

    public OfficerVillage(Long officerId, Long villageId, String communeCode, Long assignedBy) {
        this.id = new OfficerVillageId(officerId, villageId);
        this.communeCode = communeCode;
        this.assignedBy = assignedBy;
    }

    public OfficerVillageId getId() {
        return id;
    }

    public String getCommuneCode() {
        return communeCode;
    }
}
