package com.paylink.paylink.wallet;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

@Component
public class SimulatedCardGateway implements CardGateway {

    @Override
    public boolean charge(UUID accountHolderId, BigDecimal amount) {
        // Simulation only: every card charge succeeds.
        return true;
    }
}