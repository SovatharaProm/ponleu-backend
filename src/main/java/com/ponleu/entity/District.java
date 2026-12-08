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
@Table(name = "districts")
public class District {

    @Id
    @Column(name = "code")
    private String code;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "province_code")
    private Province province;

    @Column(name = "name_en", nullable = false)
    private String nameEn;

    @Column(name = "name_kh", nullable = false)
    private String nameKh;

    protected District() {
    }

    public String getCode() {
        return code;
    }

    public Province getProvince() {
        return province;
    }

    public Area toArea() {
        return new Area(code, nameEn, nameKh);
    }
}
