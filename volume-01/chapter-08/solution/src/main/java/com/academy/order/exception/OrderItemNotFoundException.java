package com.academy.order.exception;
public class OrderItemNotFoundException extends RuntimeException {
    public OrderItemNotFoundException(Long orderId, Long itemId) {
        super("Item " + itemId + " not found in order " + orderId);
    }
}
