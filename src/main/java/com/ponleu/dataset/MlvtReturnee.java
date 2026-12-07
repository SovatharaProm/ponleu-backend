package com.ponleu.dataset;

import com.ponleu.ingestion.EmploymentStatus;
import com.ponleu.ingestion.ReturneeRecord;
import com.ponleu.integration.PersonName;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(schema = "dataset", name = "mlvt_returnees")
public class MlvtReturnee {

    @Id
    @Column(name = "returnee_id")
    private String returneeId;

    @Column(name = "person_id")
    private String personId;

    @Column(name = "full_name_en", nullable = false)
    private String fullNameEn;

    @Column(name = "full_name_kh", nullable = false)
    private String fullNameKh;

    @Column(name = "return_date", nullable = false)
    private LocalDate returnDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "employment_status", nullable = false)
    private EmploymentStatus employmentStatus;

    @Column(name = "commune_code")
    private String communeCode;

    @Column(name = "village_code")
    private String villageCode;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected MlvtReturnee() {
    }

    String getReturneeId() {
        return returneeId;
    }

    PersonName name() {
        return new PersonName(fullNameEn, fullNameKh);
    }

    ReturneeRecord toRecord() {
        return new ReturneeRecord(returneeId, personId, returnDate, employmentStatus, communeCode, villageCode, updatedAt);
    }

    DatasetCursor position() {
        return new DatasetCursor(updatedAt, returneeId);
    }
}
