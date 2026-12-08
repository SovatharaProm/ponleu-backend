package com.ponleu.entity;

import com.ponleu.enums.DisabilityLevel;
import com.ponleu.enums.MaritalStatus;
import com.ponleu.enums.RelationshipToHead;
import com.ponleu.enums.Sex;
import com.ponleu.enums.VitalStatus;
import com.ponleu.model.MemberData;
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

@Entity
@Table(name = "idpoor_household_members")
public class IdpoorHouseholdMember {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "idpoor_household_id")
    private IdpoorHousehold household;

    @Column(name = "position", nullable = false)
    private int position;

    @Column(name = "national_id_hash")
    private String nationalIdHash;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "national_id_encrypted")
    private String nationalId;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "full_name_kh_encrypted")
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

    @Enumerated(EnumType.STRING)
    @Column(name = "relationship_to_head", nullable = false)
    private RelationshipToHead relationshipToHead;

    @Enumerated(EnumType.STRING)
    @Column(name = "marital_status")
    private MaritalStatus maritalStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "disability", nullable = false)
    private DisabilityLevel disability;

    @Enumerated(EnumType.STRING)
    @Column(name = "vital_status", nullable = false)
    private VitalStatus vitalStatus;

    protected IdpoorHouseholdMember() {
    }

    IdpoorHouseholdMember(IdpoorHousehold household, int position, MemberData data) {
        this.household = household;
        this.position = position;
        this.nationalIdHash = data.nationalIdHash();
        this.nationalId = data.nationalId();
        this.fullNameKh = data.fullNameKh();
        this.fullNameEn = data.fullNameEn();
        this.sex = data.sex();
        this.dateOfBirth = data.dateOfBirth();
        this.relationshipToHead = data.relationshipToHead();
        this.maritalStatus = data.maritalStatus();
        this.disability = data.disability();
        this.vitalStatus = data.vitalStatus();
    }

    public IdpoorHousehold getHousehold() {
        return household;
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

    public RelationshipToHead getRelationshipToHead() {
        return relationshipToHead;
    }

    public MaritalStatus getMaritalStatus() {
        return maritalStatus;
    }

    public DisabilityLevel getDisability() {
        return disability;
    }

    public VitalStatus getVitalStatus() {
        return vitalStatus;
    }
}
