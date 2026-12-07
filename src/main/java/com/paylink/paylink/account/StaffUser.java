package com.paylink.paylink.account;

import jakarta.persistence.*;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "staff_user")
public class StaffUser {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID staffUserId;

    @Column(name = "username", nullable = false, unique = true, length = 50)
    private String username;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 10)
    private StaffRole role;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected StaffUser() {
        // Required by JPA
    }

    public StaffUser(
            UUID staffUserId,
            String username,
            String passwordHash,
            StaffRole role
    ) {
        this.staffUserId = Objects.requireNonNull(staffUserId);
        this.role = Objects.requireNonNull(role);

        validateUsername(username);
        validatePasswordHash(passwordHash);

        this.username = username;
        this.passwordHash = passwordHash;
        this.createdAt = LocalDateTime.now();
    }

    private void validateUsername(String username) {
        if (username == null || username.isBlank()
                || username.length() > 50) {
            throw new IllegalArgumentException(
                    "Username must contain 1 to 50 characters"
            );
        }
    }

    private void validatePasswordHash(String passwordHash) {
        if (passwordHash == null || passwordHash.isBlank()
                || passwordHash.length() > 255) {
            throw new IllegalArgumentException(
                    "Password hash must contain 1 to 255 characters"
            );
        }
    }

    public UUID getStaffUserId() {
        return staffUserId;
    }

    public String getUsername() {
        return username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public StaffRole getRole() {
        return role;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}