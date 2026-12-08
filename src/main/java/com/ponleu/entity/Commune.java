package com.ponleu.entity;

import com.ponleu.dto.response.Area;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "communes")
public class Commune {

    @Id
    @Column(name = "code")
    private String code;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "district_code")
    private District district;

    @Column(name = "name_en", nullable = false)
    private String nameEn;

    @Column(name = "name_kh", nullable = false)
    private String nameKh;

    protected Commune() {
    }

    public String getCode() {
        return code;
    }

    public District getDistrict() {
        return district;
    }

    public Area toArea() {
        return new Area(code, nameEn, nameKh);
    }
}
