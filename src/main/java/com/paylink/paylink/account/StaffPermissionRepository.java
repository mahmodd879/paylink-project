package com.paylink.paylink.account;

import org.springframework.data.jpa.repository.JpaRepository;

public interface StaffPermissionRepository
        extends JpaRepository<StaffPermission, StaffPermissionId> {
}