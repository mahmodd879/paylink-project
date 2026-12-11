package com.paylink.paylink.fees;

import java.math.BigDecimal;

public interface FeeStrategy {
    BigDecimal calculate(BigDecimal amount);
}