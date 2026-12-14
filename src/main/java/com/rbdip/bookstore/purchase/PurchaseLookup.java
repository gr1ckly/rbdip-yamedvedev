package com.rbdip.bookstore.purchase;

/** Looks for an order line for the given product and customer name. */
public interface PurchaseLookup {

    boolean hasPurchase(long productId, String customerName);
}
