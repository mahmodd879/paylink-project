package com.paylink.paylink.wallet;

import java.math.BigDecimal;
import java.util.UUID;

public interface TopUpService {

    UUID topUpByCard(UUID walletId, BigDecimal amount);
}