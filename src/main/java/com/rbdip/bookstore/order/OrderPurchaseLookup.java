package com.rbdip.bookstore.order;

import com.rbdip.bookstore.purchase.PurchaseLookup;
import org.springframework.stereotype.Service;

@Service
class OrderPurchaseLookup implements PurchaseLookup {

    private final OrderItemRepository orderItemRepository;

    OrderPurchaseLookup(OrderItemRepository orderItemRepository) {
        this.orderItemRepository = orderItemRepository;
    }

    @Override
    public boolean hasPurchase(long productId, String customerName) {
        return orderItemRepository.existsPurchase(productId, customerName);
    }
}
