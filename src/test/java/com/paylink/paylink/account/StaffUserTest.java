package com.paylink.paylink.account;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class StaffUserTest {

    @Test
    void createStaffUser_shouldStoreAllFields() {

        StaffUser staff = new StaffUser(
                UUID.randomUUID(),
                "support01",
                "hashed-password",
                StaffRole.SUPPORT
        );

        assertEquals("support01", staff.getUsername());
        assertEquals("hashed-password", staff.getPasswordHash());
        assertEquals(StaffRole.SUPPORT, staff.getRole());
        assertNotNull(staff.getCreatedAt());
    }

    @Test
    void createStaffUser_shouldRejectBlankUsername() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new StaffUser(
                        UUID.randomUUID(),
                        " ",
                        "hashed-password",
                        StaffRole.SUPPORT
                )
        );
    }

    @Test
    void createStaffUser_shouldRejectUsernameExceeding50Characters() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new StaffUser(
                        UUID.randomUUID(),
                        "a".repeat(51),
                        "hashed-password",
                        StaffRole.SUPPORT
                )
        );
    }

    @Test
    void createStaffUser_shouldRejectBlankPasswordHash() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new StaffUser(
                        UUID.randomUUID(),
                        "admin01",
                        " ",
                        StaffRole.ADMIN
                )
        );
    }

    @Test
    void createStaffUser_shouldRejectPasswordHashExceeding255Characters() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new StaffUser(
                        UUID.randomUUID(),
                        "admin01",
                        "a".repeat(256),
                        StaffRole.ADMIN
                )
        );
    }

    @Test
    void createStaffUser_shouldRejectNullRole() {

        assertThrows(
                NullPointerException.class,
                () -> new StaffUser(
                        UUID.randomUUID(),
                        "admin01",
                        "hashed-password",
                        null
                )
        );
    }
}