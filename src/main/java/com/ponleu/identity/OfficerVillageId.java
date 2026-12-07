package com.ponleu.identity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class OfficerVillageId implements Serializable {

    @Column(name = "officer_id")
    private Long officerId;

    @Column(name = "village_id")
    private Long villageId;

    protected OfficerVillageId() {
    }

    public OfficerVillageId(Long officerId, Long villageId) {
        this.officerId = officerId;
        this.villageId = villageId;
    }

    public Long getOfficerId() {
        return officerId;
    }

    public Long getVillageId() {
        return villageId;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof OfficerVillageId that && Objects.equals(officerId, that.officerId) && Objects.equals(villageId, that.villageId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(officerId, villageId);
    }
}
