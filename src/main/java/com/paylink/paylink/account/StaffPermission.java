package com.paylink.paylink.account;

import jakarta.persistence.*;

import java.time.LocalDateTime;
import java.util.Objects;

@Entity
@Table(name = "staff_permission")
public class StaffPermission {

    @EmbeddedId
    private StaffPermissionId id;

    @MapsId("staffUserId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "staff_user_id", nullable = false)
    private StaffUser staffUser;

    @Column(name = "granted_at", nullable = false, updatable = false)
    private LocalDateTime grantedAt;

    protected StaffPermission() {
        // Required by JPA
    }

    public StaffPermission(
            StaffUser staffUser,
            String permissionCode
    ) {
        this.staffUser = Objects.requireNonNull(staffUser);

        this.id = new StaffPermissionId(
                staffUser.getStaffUserId(),
                permissionCode
        );

        this.grantedAt = LocalDateTime.now();
    }

    public StaffUser getStaffUser() {
        return staffUser;
    }

    public String getPermissionCode() {
        return id.getPermissionCode();
    }

    public StaffPermissionId getId() {
        return id;
    }

    public LocalDateTime getGrantedAt() {
        return grantedAt;
    }
}