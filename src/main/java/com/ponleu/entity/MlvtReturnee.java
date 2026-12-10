package com.ponleu.entity;

import com.ponleu.enums.EmploymentStatus;
import com.ponleu.enums.ReturnReason;
import com.ponleu.enums.Sex;
import com.ponleu.model.ReturneeData;
import com.ponleu.security.EncryptedDateConverter;
import com.ponleu.security.EncryptedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

@Entity
@Table(name = "mlvt_returnees")
public class MlvtReturnee {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "record_id", nullable = false, updatable = false)
    private String recordId;

    @Column(name = "camdx_transaction_id", nullable = false)
    private String camdxTransactionId;

    @Column(name = "national_id_hash")
    private String nationalIdHash;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "national_id_encrypted")
    private String nationalId;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "full_name_kh_encrypted", nullable = false)
    private String fullNameKh;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "full_name_en_encrypted", nullable = false)
    private String fullNameEn;

    @Enumerated(EnumType.STRING)
    @Column(name = "sex", nullable = false)
    private Sex sex;

    @Convert(converter = EncryptedDateConverter.class)
    @Column(name = "date_of_birth_encrypted")
    private LocalDate dateOfBirth;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "phone_encrypted")
    private String phone;

    @Column(name = "return_date", nullable = false)
    private LocalDate returnDate;

    @Column(name = "return_from", nullable = false)
    private String returnFrom;

    @Enumerated(EnumType.STRING)
    @Column(name = "return_reason", nullable = false)
    private ReturnReason returnReason;

    @Enumerated(EnumType.STRING)
    @Column(name = "employment_status")
    private EmploymentStatus employmentStatus;

    @Column(name = "reported_province_code")
    private String reportedProvinceCode;

    @Column(name = "reported_district_code")
    private String reportedDistrictCode;

    @Column(name = "reported_commune_code")
    private String reportedCommuneCode;

    @Column(name = "reported_village_code")
    private String reportedVillageCode;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "address_line1_encrypted")
    private String addressLine1;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "commune_code")
    private Commune commune;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "village_id")
    private Village village;

    @Column(name = "content_hash", nullable = false)
    private String contentHash;

    @Column(name = "changed_fields")
    private String changedFields;

    @Column(name = "source_updated_at", nullable = false)
    private OffsetDateTime sourceUpdatedAt;

    @Column(name = "created_at", insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected MlvtReturnee() {
    }

    public MlvtReturnee(ReturneeData data) {
        this.recordId = data.recordId();
        apply(data);
        this.changedFields = null;
    }

    public List<String> update(ReturneeData data) {
        List<String> changed = new ArrayList<>();
        compare(changed, "nationalId", nationalIdHash, data.nationalIdHash());
        compare(changed, "fullNameKh", fullNameKh, data.fullNameKh());
        compare(changed, "fullNameEn", fullNameEn, data.fullNameEn());
        compare(changed, "sex", sex, data.sex());
        compare(changed, "dateOfBirth", dateOfBirth, data.dateOfBirth());
        compare(changed, "phone", phone, data.phone());
        compare(changed, "returnDate", returnDate, data.returnDate());
        compare(changed, "returnFrom", returnFrom, data.returnFrom());
        compare(changed, "returnReason", returnReason, data.returnReason());
        compare(changed, "employmentStatus", employmentStatus, data.employmentStatus());
        compare(changed, "communeCode", reportedCommuneCode, data.communeCode());
        compare(changed, "villageCode", reportedVillageCode, data.villageCode());
        compare(changed, "line1", addressLine1, data.addressLine1());
        apply(data);
        addPendingChanges(changed);
        return changed;
    }

    public void addPendingChanges(List<String> changed) {
        List<String> pending = new ArrayList<>(pendingChanges());
        changed.stream().filter(field -> !pending.contains(field)).forEach(pending::add);
        this.changedFields = pending.isEmpty() ? null : String.join(",", pending);
    }

    public List<String> takeChangedFields() {
        List<String> changed = pendingChanges();
        this.changedFields = null;
        return changed;
    }

    private List<String> pendingChanges() {
        return changedFields == null ? List.of() : Arrays.asList(changedFields.split(","));
    }

    private void apply(ReturneeData data) {
        this.camdxTransactionId = data.transactionId();
        this.nationalIdHash = data.nationalIdHash();
        this.nationalId = data.nationalId();
        this.fullNameKh = data.fullNameKh();
        this.fullNameEn = data.fullNameEn();
        this.sex = data.sex();
        this.dateOfBirth = data.dateOfBirth();
        this.phone = data.phone();
        this.returnDate = data.returnDate();
        this.returnFrom = data.returnFrom();
        this.returnReason = data.returnReason();
        this.employmentStatus = data.employmentStatus();
        this.reportedProvinceCode = data.provinceCode();
        this.reportedDistrictCode = data.districtCode();
        this.reportedCommuneCode = data.communeCode();
        this.reportedVillageCode = data.villageCode();
        this.addressLine1 = data.addressLine1();
        this.commune = data.commune();
        this.village = data.village();
        this.sourceUpdatedAt = data.sourceUpdatedAt();
        this.contentHash = data.contentHash();
    }

    private static void compare(List<String> changed, String field, Object current, Object incoming) {
        if (!Objects.equals(current, incoming)) {
            changed.add(field);
        }
    }

    public Long getId() {
        return id;
    }

    public String getRecordId() {
        return recordId;
    }

    public String getCamdxTransactionId() {
        return camdxTransactionId;
    }

    public String getNationalIdHash() {
        return nationalIdHash;
    }

    public String getNationalId() {
        return nationalId;
    }

    public String getFullNameKh() {
        return fullNameKh;
    }

    public String getFullNameEn() {
        return fullNameEn;
    }

    public Sex getSex() {
        return sex;
    }

    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    public String getPhone() {
        return phone;
    }

    public LocalDate getReturnDate() {
        return returnDate;
    }

    public String getReturnFrom() {
        return returnFrom;
    }

    public ReturnReason getReturnReason() {
        return returnReason;
    }

    public EmploymentStatus getEmploymentStatus() {
        return employmentStatus;
    }

    public String getReportedCommuneCode() {
        return reportedCommuneCode;
    }

    public boolean hasReportedLocation() {
        return reportedCommuneCode != null && !reportedCommuneCode.isBlank();
    }

    public String getAddressLine1() {
        return addressLine1;
    }

    public Commune getCommune() {
        return commune;
    }

    public Village getVillage() {
        return village;
    }

    public String getContentHash() {
        return contentHash;
    }

    public OffsetDateTime getSourceUpdatedAt() {
        return sourceUpdatedAt;
    }

    public String getReportedProvinceCode() {
        return reportedProvinceCode;
    }

    public String getReportedDistrictCode() {
        return reportedDistrictCode;
    }

    public String getReportedVillageCode() {
        return reportedVillageCode;
    }
}
