package com.paylink.paylink.account;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class StaffPermissionTest {

    private StaffUser createSupportUser() {
        return new StaffUser(
                UUID.randomUUID(),
                "support01",
                "hashed-password",
                StaffRole.SUPPORT
        );
    }

    @Test
    void createPermission_shouldStoreStaffAndPermissionCode() {

        StaffUser staff = createSupportUser();

        StaffPermission permission = new StaffPermission(
                staff,
                "CUSTOMER_VERIFICATION_APPROVE"
        );

        assertEquals(staff, permission.getStaffUser());
        assertEquals(
                "CUSTOMER_VERIFICATION_APPROVE",
                permission.getPermissionCode()
        );
        assertNotNull(permission.getGrantedAt());
    }

    @Test
    void createPermission_shouldRejectBlankPermissionCode() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new StaffPermission(createSupportUser(), " ")
        );
    }

    @Test
    void createPermission_shouldRejectCodeExceeding60Characters() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new StaffPermission(
                        createSupportUser(),
                        "A".repeat(61)
                )
        );
    }

    @Test
    void createPermission_shouldRejectNullStaffUser() {

        assertThrows(
                NullPointerException.class,
                () -> new StaffPermission(
                        null,
                        "CUSTOMER_VERIFICATION_APPROVE"
                )
        );
    }
}