package com.paylink.paylink.biller.catalog;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BillerServiceRepository
        extends JpaRepository<BillerService, UUID> {
    List<BillerService> findByBiller_IdAndActiveTrue(UUID billerId);

    Optional<BillerService> findByBiller_IdAndCode(
            UUID billerId,
            String code
    );
}