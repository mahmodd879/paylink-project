package com.paylink.paylink.account;

import jakarta.persistence.*;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "account_holder")
public class AccountHolder {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID accountHolderId;

    @Enumerated(EnumType.STRING)
    @Column(name = "holder_type", nullable = false, length = 10,
            updatable = false)
    private HolderType holderType;

    @Column(name = "full_name", nullable = false, length = 100)
    private String fullName;

    @Column(name = "phone", nullable = false, unique = true, length = 20)
    private String phone;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 10)
    private AccountStatus status;

    @Column(name = "blocked_until")
    private LocalDateTime blockedUntil;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected AccountHolder() {
        // Required by JPA
    }

    public AccountHolder(
            UUID accountHolderId,
            HolderType holderType,
            String fullName,
            String phone
    ) {
        this.accountHolderId = Objects.requireNonNull(accountHolderId);
        this.holderType = Objects.requireNonNull(holderType);

        validateFullName(fullName);
        validatePhone(phone);

        this.fullName = fullName;
        this.phone = phone;
        this.status = AccountStatus.ACTIVE;
        this.blockedUntil = null;
        this.createdAt = LocalDateTime.now();
    }

    private void validateFullName(String fullName) {
        if (fullName == null || fullName.isBlank()
                || fullName.length() > 100) {
            throw new IllegalArgumentException(
                    "Full name must contain 1 to 100 characters"
            );
        }
    }

    private void validatePhone(String phone) {
        if (phone == null || phone.isBlank()
                || phone.length() > 20) {
            throw new IllegalArgumentException(
                    "Phone must contain 1 to 20 characters"
            );
        }
    }

    public void block(LocalDateTime blockedUntil) {
        Objects.requireNonNull(blockedUntil);

        if (!blockedUntil.isAfter(LocalDateTime.now())) {
            throw new IllegalArgumentException(
                    "Blocked until must be a future date"
            );
        }

        this.status = AccountStatus.BLOCKED;
        this.blockedUntil = blockedUntil;
    }

    public void activate() {
        this.status = AccountStatus.ACTIVE;
        this.blockedUntil = null;
    }

    public void blockIndefinitely() {
        this.status = AccountStatus.BLOCKED;
        this.blockedUntil = null;
    }

    public UUID getAccountHolderId() {
        return accountHolderId;
    }

    public HolderType getHolderType() {
        return holderType;
    }

    public String getFullName() {
        return fullName;
    }

    public String getPhone() {
        return phone;
    }

    public AccountStatus getStatus() {
        return status;
    }

    public LocalDateTime getBlockedUntil() {
        return blockedUntil;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}