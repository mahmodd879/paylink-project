package com.paylink.paylink.biller.catalog;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BillerInputFieldRepository
        extends JpaRepository<BillerInputField, UUID> {
    List<BillerInputField> findByService_IdOrderByFieldNameAsc(
            UUID serviceId
    );
}