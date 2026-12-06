package com.paylink.paylink.account;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface AccountHolderRepository
        extends JpaRepository<AccountHolder, UUID> {

    boolean existsByPhone(String phone);
}