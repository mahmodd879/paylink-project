package com.paylink.paylink.account;

import jakarta.persistence.*;

import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

@Entity
@Table(name = "customer")
public class Customer {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    @Id
    @Column(
            name = "account_holder_id",
            nullable = false,
            updatable = false
    )
    private UUID accountHolderId;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId
    @JoinColumn(
            name = "account_holder_id",
            nullable = false,
            updatable = false
    )
    private AccountHolder accountHolder;

    @Column(name = "email", nullable = false, unique = true, length = 150)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_level", nullable = false, length = 10)
    private VerificationLevel verificationLevel;

    protected Customer() {
        // Required by JPA
    }

    public Customer(
            AccountHolder accountHolder,
            String email,
            String passwordHash
    ) {
        this.accountHolder = Objects.requireNonNull(accountHolder);
        this.accountHolderId = accountHolder.getAccountHolderId();

        if (accountHolder.getHolderType() != HolderType.CUSTOMER) {
            throw new IllegalArgumentException(
                    "Account holder must be a customer"
            );
        }

        validateEmail(email);
        validatePasswordHash(passwordHash);

        this.email = email.trim();
        this.passwordHash = passwordHash;
        this.verificationLevel = VerificationLevel.BASIC;
    }

    private void validateEmail(String email) {
        if (email == null || email.isBlank()
                || email.trim().length() > 150
                || !EMAIL_PATTERN.matcher(email.trim()).matches()) {
            throw new IllegalArgumentException(
                    "Invalid email address"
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

    // Package-private: verification should be triggered through
    // the authorized application service.
    void markVerified() {
        if (verificationLevel == VerificationLevel.VERIFIED) {
            throw new IllegalStateException(
                    "Customer is already verified"
            );
        }

        this.verificationLevel = VerificationLevel.VERIFIED;
    }

    public UUID getAccountHolderId() {
        return accountHolderId;
    }

    public AccountHolder getAccountHolder() {
        return accountHolder;
    }

    public String getEmail() {
        return email;
    }

    public VerificationLevel getVerificationLevel() {
        return verificationLevel;
    }
}