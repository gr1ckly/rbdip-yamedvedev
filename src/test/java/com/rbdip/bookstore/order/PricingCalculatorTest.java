package com.rbdip.bookstore.order;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PricingCalculatorTest {

    private final PricingCalculator calculator = new PricingCalculator();

    @ParameterizedTest
    @CsvSource({
        "10, 10, regular, NONE, 100.00",
        "10, 11, regular, NONE, 104.50",
        "100, 1, vip, SAVE10, 80.00",
        "100, 1, wholesale, SAVE20PERCENT, 68.00",
        "100, 1, unknown, unknown, 100.00",
        "7.50, 1, regular, SAVE10, 0.00",
        "10, -1, regular, NONE, 0.00",
        "10, 0, regular, NONE, 0.00",
        "1000, 1, regular, NONE, 1000.00",
        "1000.01, 1, regular, NONE, 980.01",
        "1010, 1, regular, SAVE10, 1000.00",
        "0.05, 1, vip, NONE, 0.05"
    })
    void characterizesPricing(String price, int quantity, String customer, String coupon, String expected) {
        var item = new PricingCalculator.LineItem(new BigDecimal(price), quantity);
        assertThat(calculator.calculateOrderTotal(List.of(item), customer, coupon))
                .isEqualTo(new BigDecimal(expected));
    }

    @Test
    void emptyOrderWithNullOptionsHasZeroTotal() {
        assertThat(calculator.calculateOrderTotal(List.of(), null, null)).isEqualTo(new BigDecimal("0.00"));
    }

    @Test
    void bulkDiscountAppliesPerLineAndRoundingAppliesToTheTotal() {
        var first = new PricingCalculator.LineItem(new BigDecimal("0.05"), 10);
        var second = new PricingCalculator.LineItem(new BigDecimal("0.05"), 11);

        assertThat(calculator.calculateOrderTotal(List.of(first, second), null, null))
                .isEqualTo(new BigDecimal("1.02"));
    }
}
