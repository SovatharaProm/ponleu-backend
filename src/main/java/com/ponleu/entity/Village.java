package com.ponleu.entity;

import com.ponleu.dto.response.Area;
import com.ponleu.enums.VillageValidationStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "villages")
public class Village {

    @Id
    @Column(name = "id")
    private Long id;

    @Column(name = "code", nullable = false)
    private String code;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "commune_code")
    private Commune commune;

    @Column(name = "name_en", nullable = false)
    private String nameEn;

    @Column(name = "name_kh", nullable = false)
    private String nameKh;

    @Enumerated(EnumType.STRING)
    @Column(name = "validation_status", nullable = false)
    private VillageValidationStatus status;

    protected Village() {
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public Commune getCommune() {
        return commune;
    }

    public Area toArea() {
        return new Area(code, nameEn, nameKh);
    }
}
