package com.ponleu.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class OfficerCommuneId implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Column(name = "officer_id")
    private Long officerId;

    @Column(name = "commune_code")
    private String communeCode;

    protected OfficerCommuneId() {
    }

    public OfficerCommuneId(Long officerId, String communeCode) {
        this.officerId = officerId;
        this.communeCode = communeCode;
    }

    public Long getOfficerId() {
        return officerId;
    }

    public String getCommuneCode() {
        return communeCode;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof OfficerCommuneId that && Objects.equals(officerId, that.officerId) && Objects.equals(communeCode, that.communeCode);
    }

    @Override
    public int hashCode() {
        return Objects.hash(officerId, communeCode);
    }
}
