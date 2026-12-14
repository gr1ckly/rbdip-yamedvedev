package com.rbdip.bookstore.order;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class PricingDiscountInteractionTest {

    private final PricingCalculator calculator = new PricingCalculator();

    @Test
    void appliesFixedCouponAfterCustomerDiscountAndBeforeLargeOrderDiscount() {
        var bulk = new PricingCalculator.LineItem(new BigDecimal("100.00"), 11);
        var regular = new PricingCalculator.LineItem(new BigDecimal("20.00"), 10);

        // 1045 + 200, then VIP (-10%), then SAVE10, then the large-order discount (-2%).
        assertThat(calculator.calculateOrderTotal(List.of(bulk, regular), "vip", "SAVE10"))
                .isEqualTo(new BigDecimal("1088.29"));
    }

    @Test
    void evaluatesLargeOrderThresholdBeforeRoundingToCents() {
        var item = new PricingCalculator.LineItem(new BigDecimal("1000.0001"), 1);

        // Rounding the subtotal first would make it equal to the threshold.
        assertThat(calculator.calculateOrderTotal(List.of(item), null, null))
                .isEqualTo(new BigDecimal("980.00"));
    }
}
