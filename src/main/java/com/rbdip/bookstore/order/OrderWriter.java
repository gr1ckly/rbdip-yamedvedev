package com.rbdip.bookstore.order;

import com.rbdip.bookstore.product.Product;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
class OrderWriter {

    private static final String NEW_STATUS = "new";

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;

    OrderWriter(OrderRepository orderRepository, OrderItemRepository orderItemRepository) {
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
    }

    Order save(CreateOrderRequest request, List<OrderLine> lines) {
        Order order = orderRepository.save(new Order(
                request.customerFullName(), request.customerAddress(), request.customerPhone(), NEW_STATUS));
        for (OrderLine line : lines) {
            Product product = line.product();
            orderItemRepository.save(
                    new OrderItem(order.getId(), product.getName(), product.getPrice(), line.quantity()));
        }
        return order;
    }
}
