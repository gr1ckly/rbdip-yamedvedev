package com.rbdip.bookstore.order;

import com.rbdip.bookstore.customer.Customer;
import com.rbdip.bookstore.customer.CustomerRepository;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
class OrderWriter {

    private static final String NEW_STATUS = "new";

    private final CustomerRepository customerRepository;
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;

    OrderWriter(CustomerRepository customerRepository, OrderRepository orderRepository,
                OrderItemRepository orderItemRepository) {
        this.customerRepository = customerRepository;
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
    }

    Order save(CreateOrderRequest request, List<OrderLine> lines) {
        customerRepository.lockForWrite();
        long customerId = customerRepository.findOrCreateId(
                request.customerFullName(), request.customerAddress(), request.customerPhone());
        Customer customer = customerRepository.getReferenceById(customerId);

        Order order = orderRepository.save(new Order(customer, NEW_STATUS));
        for (OrderLine line : lines) {
            orderItemRepository.save(new OrderItem(order.getId(), line.product(), line.quantity()));
        }
        return order;
    }
}
