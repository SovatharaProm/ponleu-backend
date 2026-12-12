package com.ponleu.entity;

import com.ponleu.enums.AreaLevel;
import com.ponleu.enums.CommuneMatch;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "source_areas")
public class SourceArea {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "camdx_area_id", nullable = false, unique = true, updatable = false)
    private String camdxAreaId;

    @Column(name = "camdx_area_code", nullable = false)
    private String camdxAreaCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "level", nullable = false)
    private AreaLevel level;

    @Column(name = "name_kh", nullable = false)
    private String nameKh;

    @Column(name = "name_en", nullable = false)
    private String nameEn;

    @Column(name = "parent_code")
    private String parentCode;

    @Column(name = "commune_code")
    private String communeCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "commune_match")
    private CommuneMatch communeMatch;

    protected SourceArea() {
    }

    public SourceArea(String camdxAreaId) {
        this.camdxAreaId = camdxAreaId;
    }

    public void describe(String camdxAreaCode, AreaLevel level, String nameKh, String nameEn, String parentCode) {
        this.camdxAreaCode = camdxAreaCode;
        this.level = level;
        this.nameKh = nameKh;
        this.nameEn = nameEn;
        this.parentCode = parentCode;
    }

    public boolean isLinked() {
        return communeCode != null;
    }

    public Long getId() {
        return id;
    }

    public String getCamdxAreaId() {
        return camdxAreaId;
    }

    public AreaLevel getLevel() {
        return level;
    }

    public String getNameEn() {
        return nameEn;
    }

    public String getCommuneCode() {
        return communeCode;
    }

    public CommuneMatch getCommuneMatch() {
        return communeMatch;
    }
}
