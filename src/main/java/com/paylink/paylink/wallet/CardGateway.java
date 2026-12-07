package com.paylink.paylink.wallet;

import java.math.BigDecimal;
import java.util.UUID;

public interface CardGateway {

    boolean charge(UUID accountHolderId, BigDecimal amount);
}