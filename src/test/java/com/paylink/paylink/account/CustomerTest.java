package com.paylink.paylink.account;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CustomerTest {

    private AccountHolder createCustomerHolder() {
        return new AccountHolder(
                UUID.randomUUID(),
                HolderType.CUSTOMER,
                "Mona Ahmed",
                "01012345678"
        );
    }

    @Test
    void createCustomer_shouldStartAsBasic() {

        AccountHolder holder = createCustomerHolder();

        Customer customer = new Customer(
                holder,
                "mona@example.com",
                "hashed-password"
        );

        assertEquals(holder, customer.getAccountHolder());
        assertEquals("mona@example.com", customer.getEmail());
        assertEquals(VerificationLevel.BASIC,
                customer.getVerificationLevel());
    }

    @Test
    void createCustomer_shouldRejectNonCustomerHolder() {

        AccountHolder agentHolder = new AccountHolder(
                UUID.randomUUID(),
                HolderType.AGENT,
                "Ahmed Ali",
                "01098765432"
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> new Customer(
                        agentHolder,
                        "ahmed@example.com",
                        "hashed-password"
                )
        );
    }

    @Test
    void createCustomer_shouldRejectInvalidEmail() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new Customer(
                        createCustomerHolder(),
                        "invalid-email",
                        "hashed-password"
                )
        );
    }

    @Test
    void createCustomer_shouldRejectBlankEmail() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new Customer(
                        createCustomerHolder(),
                        "   ",
                        "hashed-password"
                )
        );
    }

    @Test
    void createCustomer_shouldRejectEmailExceeding150Characters() {

        String longEmail = "a".repeat(140) + "@example.com";

        assertThrows(
                IllegalArgumentException.class,
                () -> new Customer(
                        createCustomerHolder(),
                        longEmail,
                        "hashed-password"
                )
        );
    }

    @Test
    void createCustomer_shouldRejectBlankPasswordHash() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new Customer(
                        createCustomerHolder(),
                        "mona@example.com",
                        " "
                )
        );
    }

    @Test
    void createCustomer_shouldRejectPasswordHashExceeding255Characters() {

        String longHash = "a".repeat(256);

        assertThrows(
                IllegalArgumentException.class,
                () -> new Customer(
                        createCustomerHolder(),
                        "mona@example.com",
                        longHash
                )
        );
    }

    @Test
    void markVerified_shouldUpgradeCustomerLevel() {

        Customer customer = new Customer(
                createCustomerHolder(),
                "mona@example.com",
                "hashed-password"
        );

        customer.markVerified();

        assertEquals(
                VerificationLevel.VERIFIED,
                customer.getVerificationLevel()
        );
    }

    @Test
    void markVerified_shouldRejectRepeatedVerification() {

        Customer customer = new Customer(
                createCustomerHolder(),
                "mona@example.com",
                "hashed-password"
        );

        customer.markVerified();

        assertThrows(
                IllegalStateException.class,
                customer::markVerified
        );
    }
}