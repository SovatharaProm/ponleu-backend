package com.ponleu.entity;

import com.ponleu.enums.AssessmentStatus;
import com.ponleu.enums.EquityCardLevel;
import com.ponleu.enums.EquityCardStatus;
import com.ponleu.enums.RegistrationStatus;
import com.ponleu.enums.RegistrationUnit;
import com.ponleu.model.HouseholdData;
import com.ponleu.model.MemberData;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "idpoor_households")
public class IdpoorHousehold {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "household_id", nullable = false, updatable = false)
    private String householdId;

    @Column(name = "camdx_transaction_id", nullable = false)
    private String camdxTransactionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "registration_status")
    private RegistrationStatus registrationStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "registration_unit")
    private RegistrationUnit registrationUnit;

    @Enumerated(EnumType.STRING)
    @Column(name = "card_status")
    private EquityCardStatus cardStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "card_level")
    private EquityCardLevel cardLevel;

    @Column(name = "card_expires_on")
    private LocalDate cardExpiresOn;

    @Enumerated(EnumType.STRING)
    @Column(name = "assessment_status")
    private AssessmentStatus assessmentStatus;

    @Column(name = "assessment_reference")
    private String assessmentReference;

    @Column(name = "last_assessed_on")
    private LocalDate lastAssessedOn;

    @Column(name = "reported_province_code")
    private String reportedProvinceCode;

    @Column(name = "reported_district_code")
    private String reportedDistrictCode;

    @Column(name = "reported_commune_code")
    private String reportedCommuneCode;

    @Column(name = "reported_village_code")
    private String reportedVillageCode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "commune_code")
    private Commune commune;

    @Column(name = "content_hash", nullable = false)
    private String contentHash;

    @Column(name = "source_updated_at", nullable = false)
    private OffsetDateTime sourceUpdatedAt;

    @OneToMany(mappedBy = "household", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position")
    private List<IdpoorHouseholdMember> members = new ArrayList<>();

    protected IdpoorHousehold() {
    }

    public IdpoorHousehold(String householdId) {
        this.householdId = householdId;
    }

    public void apply(HouseholdData data) {
        this.camdxTransactionId = data.transactionId();
        this.registrationStatus = data.registrationStatus();
        this.registrationUnit = data.registrationUnit();
        this.cardStatus = data.cardStatus();
        this.cardLevel = data.cardLevel();
        this.cardExpiresOn = data.cardExpiresOn();
        this.assessmentStatus = data.assessmentStatus();
        this.assessmentReference = data.assessmentReference();
        this.lastAssessedOn = data.lastAssessedOn();
        this.reportedProvinceCode = data.provinceCode();
        this.reportedDistrictCode = data.districtCode();
        this.reportedCommuneCode = data.communeCode();
        this.reportedVillageCode = data.villageCode();
        this.commune = data.commune();
        this.contentHash = data.contentHash();
        this.sourceUpdatedAt = data.sourceUpdatedAt();
    }

    public void clearMembers() {
        members.clear();
    }

    public void addMembers(List<MemberData> incoming) {
        for (int position = 0; position < incoming.size(); position++) {
            members.add(new IdpoorHouseholdMember(this, position, incoming.get(position)));
        }
    }

    public Long getId() {
        return id;
    }

    public String getHouseholdId() {
        return householdId;
    }

    public RegistrationStatus getRegistrationStatus() {
        return registrationStatus;
    }

    public RegistrationUnit getRegistrationUnit() {
        return registrationUnit;
    }

    public EquityCardStatus getCardStatus() {
        return cardStatus;
    }

    public EquityCardLevel getCardLevel() {
        return cardLevel;
    }

    public LocalDate getCardExpiresOn() {
        return cardExpiresOn;
    }

    public AssessmentStatus getAssessmentStatus() {
        return assessmentStatus;
    }

    public String getAssessmentReference() {
        return assessmentReference;
    }

    public LocalDate getLastAssessedOn() {
        return lastAssessedOn;
    }

    public String getReportedCommuneCode() {
        return reportedCommuneCode;
    }

    public String getContentHash() {
        return contentHash;
    }

    public OffsetDateTime getSourceUpdatedAt() {
        return sourceUpdatedAt;
    }

    public List<IdpoorHouseholdMember> getMembers() {
        return members;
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
