package com.rbdip.bookstore.order;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {

    private final OrderRequestValidator validator;
    private final PricingCalculator pricingCalculator;
    private final OrderWriter orderWriter;
    private final OrderConfirmationNotifier confirmationNotifier;

    OrderService(
            OrderRequestValidator validator,
            PricingCalculator pricingCalculator,
            OrderWriter orderWriter,
            OrderConfirmationNotifier confirmationNotifier) {
        this.validator = validator;
        this.pricingCalculator = pricingCalculator;
        this.orderWriter = orderWriter;
        this.confirmationNotifier = confirmationNotifier;
    }

    @Transactional
    public Order createOrder(CreateOrderRequest request) {
        List<OrderLine> lines = validator.validateAndResolveItems(request);
        List<PricingCalculator.LineItem> pricingItems = lines.stream()
                .map(line -> new PricingCalculator.LineItem(line.product().getPrice(), line.quantity()))
                .toList();
        BigDecimal total = pricingCalculator.calculateOrderTotal(
                pricingItems, request.customerType(), request.couponCode());

        Order order = orderWriter.save(request, lines);
        confirmationNotifier.send(order.getCustomerFullName(), order.getId(), total);
        return order;
    }
}
