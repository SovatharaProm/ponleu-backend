package com.ponleu.entity;

import com.ponleu.enums.Role;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.Generated;

@Entity
@DynamicUpdate
@Table(name = "users")
public class UserAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "username", nullable = false, unique = true)
    private String username;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(name = "full_name", nullable = false)
    private String fullName;

    @Column(name = "email", unique = true)
    private String email;

    @Column(name = "has_temporary_password", nullable = false)
    private boolean temporaryPassword;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false)
    private Role role;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    @Column(name = "created_by_id")
    private Long createdBy;

    @Column(name = "suspended_at")
    private OffsetDateTime suspendedAt;

    @Column(name = "suspended_by_id")
    private Long suspendedById;

    @Column(name = "suspension_reason")
    private String suspensionReason;

    @Generated
    @Column(name = "created_at", insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected UserAccount() {
    }

    public UserAccount(String username, String passwordHash, boolean temporaryPassword, String fullName, String email, Role role, Long createdBy) {
        this.username = username;
        this.passwordHash = passwordHash;
        this.temporaryPassword = temporaryPassword;
        this.fullName = fullName;
        this.email = email;
        this.role = role;
        this.active = true;
        this.createdBy = createdBy;
    }

    public Long getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getFullName() {
        return fullName;
    }

    public String getEmail() {
        return email;
    }

    public boolean hasTemporaryPassword() {
        return temporaryPassword;
    }

    public Role getRole() {
        return role;
    }

    public boolean isActive() {
        return active;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public void assignTemporaryPassword(String passwordHash) {
        this.passwordHash = passwordHash;
        this.temporaryPassword = true;
    }

    public void changePassword(String passwordHash) {
        this.passwordHash = passwordHash;
        this.temporaryPassword = false;
    }

    public void rename(String fullName) {
        this.fullName = fullName;
    }

    public void changeEmail(String email) {
        this.email = email;
    }

    public void changeRole(Role role) {
        this.role = role;
    }

    public void suspend(Long suspendedById, String reason, OffsetDateTime at) {
        this.active = false;
        this.suspendedAt = at;
        this.suspendedById = suspendedById;
        this.suspensionReason = reason;
    }

    public void reinstate() {
        this.active = true;
        this.suspendedAt = null;
        this.suspendedById = null;
        this.suspensionReason = null;
    }

    public OffsetDateTime getSuspendedAt() {
        return suspendedAt;
    }

    public Long getSuspendedById() {
        return suspendedById;
    }

    public String getSuspensionReason() {
        return suspensionReason;
    }
}
