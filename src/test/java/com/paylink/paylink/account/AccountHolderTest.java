package com.paylink.paylink.account;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AccountHolderTest {

    @Test
    void createAccountHolder_shouldStartAsActive() {

        AccountHolder holder = new AccountHolder(
                UUID.randomUUID(),
                HolderType.CUSTOMER,
                "Mona Ahmed",
                "01012345678"
        );

        assertEquals(HolderType.CUSTOMER, holder.getHolderType());
        assertEquals(AccountStatus.ACTIVE, holder.getStatus());
        assertEquals("Mona Ahmed", holder.getFullName());
        assertEquals("01012345678", holder.getPhone());
        assertNotNull(holder.getCreatedAt());
        assertNull(holder.getBlockedUntil());
    }

    @Test
    void createAccountHolder_shouldRejectBlankName() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new AccountHolder(
                        UUID.randomUUID(),
                        HolderType.CUSTOMER,
                        "   ",
                        "01012345678"
                )
        );
    }

    @Test
    void createAccountHolder_shouldRejectBlankPhone() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new AccountHolder(
                        UUID.randomUUID(),
                        HolderType.CUSTOMER,
                        "Mona Ahmed",
                        " "
                )
        );
    }

    @Test
    void createAccountHolder_shouldRejectNameExceeding100Characters() {

        String longName = "A".repeat(101);

        assertThrows(
                IllegalArgumentException.class,
                () -> new AccountHolder(
                        UUID.randomUUID(),
                        HolderType.CUSTOMER,
                        longName,
                        "01012345678"
                )
        );
    }

    @Test
    void createAccountHolder_shouldRejectPhoneExceeding20Characters() {

        String longPhone = "1".repeat(21);

        assertThrows(
                IllegalArgumentException.class,
                () -> new AccountHolder(
                        UUID.randomUUID(),
                        HolderType.CUSTOMER,
                        "Mona Ahmed",
                        longPhone
                )
        );
    }

    @Test
    void block_shouldChangeStatusAndStoreBlockedUntil() {

        AccountHolder holder = new AccountHolder(
                UUID.randomUUID(),
                HolderType.CUSTOMER,
                "Mona Ahmed",
                "01012345678"
        );

        LocalDateTime blockedUntil = LocalDateTime.now().plusDays(3);

        holder.block(blockedUntil);

        assertEquals(AccountStatus.BLOCKED, holder.getStatus());
        assertEquals(blockedUntil, holder.getBlockedUntil());
    }

    @Test
    void activate_shouldClearBlockInformation() {

        AccountHolder holder = new AccountHolder(
                UUID.randomUUID(),
                HolderType.CUSTOMER,
                "Mona Ahmed",
                "01012345678"
        );

        holder.block(LocalDateTime.now().plusDays(3));
        holder.activate();

        assertEquals(AccountStatus.ACTIVE, holder.getStatus());
        assertNull(holder.getBlockedUntil());
    }
}