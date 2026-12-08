package com.ponleu.entity;

import com.ponleu.dto.response.Area;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "provinces")
public class Province {

    @Id
    @Column(name = "code")
    private String code;

    @Column(name = "name_en", nullable = false)
    private String nameEn;

    @Column(name = "name_kh", nullable = false)
    private String nameKh;

    protected Province() {
    }

    public String getCode() {
        return code;
    }

    public Area toArea() {
        return new Area(code, nameEn, nameKh);
    }
}
