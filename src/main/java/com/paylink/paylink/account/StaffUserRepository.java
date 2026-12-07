package com.paylink.paylink.account;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface StaffUserRepository
        extends JpaRepository<StaffUser, UUID> {
}