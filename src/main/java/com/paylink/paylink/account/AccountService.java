package com.paylink.paylink.account;

import java.util.UUID;

public interface AccountService {

    /** FR-1: creates the customer (BASIC level) and their wallet. */
    UUID registerCustomer(
            String fullName,
            String phone,
            String email,
            String passwordHash
    );

    /** FR-2: needs the VERIFICATION_APPROVE permission. */
    void upgradeToVerified(UUID customerId, UUID staffUserId);

    /** FR-21: needs the ACCOUNT_BLOCK permission. */
    void blockAccount(UUID accountHolderId, UUID staffUserId, String reason);

    /** FR-21: needs the ACCOUNT_BLOCK permission. */
    void unblockAccount(UUID accountHolderId, UUID staffUserId, String reason);

    /** Used by the fraud checks. A timed block that expired is not blocked. */
    boolean isBlocked(UUID accountHolderId);

    /** Used by the payment limits (BASIC 5,000 / VERIFIED 30,000). */
    VerificationLevel getVerificationLevel(UUID customerId);
}
