package com.paylink.paylink.account;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

@Embeddable
public class StaffPermissionId implements Serializable {

    @Column(name = "staff_user_id", nullable = false)
    private UUID staffUserId;

    @Column(name = "permission_code", nullable = false, length = 60)
    private String permissionCode;

    protected StaffPermissionId() {
        // Required by JPA
    }

    public StaffPermissionId(UUID staffUserId, String permissionCode) {
        this.staffUserId = Objects.requireNonNull(staffUserId);

        if (permissionCode == null
                || permissionCode.isBlank()
                || permissionCode.length() > 60) {
            throw new IllegalArgumentException(
                    "Permission code must contain 1 to 60 characters"
            );
        }

        this.permissionCode = permissionCode;
    }

    public UUID getStaffUserId() {
        return staffUserId;
    }

    public String getPermissionCode() {
        return permissionCode;
    }

    @Override
    public boolean equals(Object object) {
        if (this == object) return true;

        if (!(object instanceof StaffPermissionId that)) {
            return false;
        }

        return Objects.equals(staffUserId, that.staffUserId)
                && Objects.equals(permissionCode, that.permissionCode);
    }

    @Override
    public int hashCode() {
        return Objects.hash(staffUserId, permissionCode);
    }
}