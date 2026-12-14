package com.rbdip.bookstore.order;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class PricingCalculator {

    private static final int BULK_QUANTITY_THRESHOLD = 10;
    private static final int CURRENCY_SCALE = 2;
    private static final BigDecimal BULK_MULTIPLIER = new BigDecimal("0.95");
    private static final BigDecimal VIP_MULTIPLIER = new BigDecimal("0.9");
    private static final BigDecimal WHOLESALE_MULTIPLIER = new BigDecimal("0.85");
    private static final BigDecimal FIXED_COUPON_DISCOUNT = BigDecimal.TEN;
    private static final BigDecimal PERCENT_COUPON_MULTIPLIER = new BigDecimal("0.8");
    private static final BigDecimal LARGE_ORDER_THRESHOLD = new BigDecimal("1000");
    private static final BigDecimal LARGE_ORDER_MULTIPLIER = new BigDecimal("0.98");

    public record LineItem(BigDecimal price, int quantity) {
    }

    public BigDecimal calculateOrderTotal(List<LineItem> items, String customerType, String couponCode) {
        BigDecimal subtotal = items.stream().map(PricingCalculator::calculateLineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal customerTotal = applyCustomerDiscount(subtotal, customerType);
        BigDecimal total = applyCoupon(customerTotal, couponCode).max(BigDecimal.ZERO);
        if (total.compareTo(LARGE_ORDER_THRESHOLD) > 0) {
            total = total.multiply(LARGE_ORDER_MULTIPLIER);
        }
        return total.setScale(CURRENCY_SCALE, RoundingMode.HALF_UP);
    }

    private static BigDecimal calculateLineTotal(LineItem item) {
        BigDecimal total = item.price().multiply(BigDecimal.valueOf(item.quantity()));
        return item.quantity() > BULK_QUANTITY_THRESHOLD ? total.multiply(BULK_MULTIPLIER) : total;
    }

    private static BigDecimal applyCustomerDiscount(BigDecimal total, String customerType) {
        return switch (customerType) {
            case "vip" -> total.multiply(VIP_MULTIPLIER);
            case "wholesale" -> total.multiply(WHOLESALE_MULTIPLIER);
            case null, default -> total;
        };
    }

    private static BigDecimal applyCoupon(BigDecimal total, String couponCode) {
        return switch (couponCode) {
            case "SAVE10" -> total.subtract(FIXED_COUPON_DISCOUNT);
            case "SAVE20PERCENT" -> total.multiply(PERCENT_COUPON_MULTIPLIER);
            case null, default -> total;
        };
    }
}
