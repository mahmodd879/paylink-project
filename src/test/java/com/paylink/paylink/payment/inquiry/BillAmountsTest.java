package com.paylink.paylink.payment.inquiry;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BillAmountsTest {

    private static final BigDecimal BILL = new BigDecimal("200.00");
    private static final BigDecimal FEE = new BigDecimal("5.00");
    private static final BigDecimal TOTAL = new BigDecimal("205.00");

    @Test
    void validAmountsKeepTheirValues() {

        BillAmounts amounts = new BillAmounts(BILL, FEE, TOTAL);

        assertEquals(0, BILL.compareTo(amounts.billAmount()));
        assertEquals(0, FEE.compareTo(amounts.serviceFee()));
        assertEquals(0, TOTAL.compareTo(amounts.totalAmount()));
    }

    @Test
    void billAmountMustBePositive() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new BillAmounts(BigDecimal.ZERO, FEE, FEE)
        );
    }

    @Test
    void serviceFeeCannotBeNegative() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new BillAmounts(
                        BILL,
                        new BigDecimal("-5.00"),
                        new BigDecimal("195.00")
                )
        );
    }

    @Test
    void totalMustEqualBillPlusFee() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new BillAmounts(
                        BILL,
                        FEE,
                        new BigDecimal("206.00")
                )
        );
    }

    @Test
    void amountsCannotHaveMoreThanTwoDecimalPlaces() {

        BigDecimal tooPrecise = new BigDecimal("200.001");

        assertThrows(
                IllegalArgumentException.class,
                () -> new BillAmounts(
                        tooPrecise,
                        BigDecimal.ZERO,
                        tooPrecise
                )
        );
    }

    @Test
    void amountsMustFitNumeric19And2() {

        BigDecimal tooLarge =
                new BigDecimal("1234567890123456789.00");

        assertThrows(
                IllegalArgumentException.class,
                () -> new BillAmounts(
                        tooLarge,
                        BigDecimal.ZERO,
                        tooLarge
                )
        );
    }
}
