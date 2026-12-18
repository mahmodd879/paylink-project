package com.paylink.paylink.biller.catalog;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BillerRepository extends JpaRepository<Biller, UUID> {
    Optional<Biller> findByCode(String code);

    List<Biller> findByStatus(Biller.Status status);
}