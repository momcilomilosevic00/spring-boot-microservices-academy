package com.academy.order.service;

import com.academy.order.dto.*;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class OrderService {
    private final OrderPersistenceService persistence;
    private final com.academy.order.idempotency.DurableIdempotencyService idempotency;
    public OrderService(OrderPersistenceService persistence,
            com.academy.order.idempotency.DurableIdempotencyService idempotency) {
        this.persistence = persistence;
        this.idempotency = idempotency;
    }

    public OrderResponse getOrder() {
        return new OrderResponse(1L,
            List.of(new OrderItemResponse(1L, "Laptop", 2)), "CREATED");
    }

    public OrderResponse createOrder(String key, CreateOrderRequest request) {
        return idempotency.create(key, request);
    }

    public OrderResponse getOrderById(Long id) { return persistence.get(id); }
    public List<OrderResponse> getAllOrders() { return persistence.all(); }
    public OrderResponse updateOrder(Long id, UpdateOrderRequest request) {
        return persistence.replace(id, request);
    }
    public OrderResponse addItem(Long id, CreateOrderItemRequest request) {
        return persistence.add(id, request);
    }
    public OrderResponse patchItem(Long id, Long itemId, PatchOrderItemRequest request) {
        return persistence.patch(id, itemId, request);
    }
    public void removeItem(Long id, Long itemId) { persistence.remove(id, itemId); }
    public void deleteOrder(Long id) { persistence.delete(id); }
}
