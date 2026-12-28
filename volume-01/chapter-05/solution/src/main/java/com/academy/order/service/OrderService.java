package com.academy.order.service;

import com.academy.order.dto.*;
import com.academy.order.exception.*;
import com.academy.order.idempotency.IdempotencyEntry;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;

@Service
public class OrderService {
    private final OrderPersistenceService persistence;
    private final Map<String, IdempotencyEntry> idempotencyStore =
        new ConcurrentHashMap<>();

    public OrderService(OrderPersistenceService persistence) {
        this.persistence = persistence;
    }

    public OrderResponse getOrder() {
        return new OrderResponse(1L,
            List.of(new OrderItemResponse(1L, "Laptop", 2)), "CREATED");
    }

    public OrderResponse createOrder(String key, CreateOrderRequest request) {
        if (key == null || key.isBlank() || key.length() > 128)
            throw new IllegalArgumentException("Invalid idempotency key");

        IdempotencyEntry entry = idempotencyStore.computeIfAbsent(key, ignored -> {
            OrderResponse order = persistence.create(request);
            return new IdempotencyEntry(request, order.id());
        });
        if (!entry.request().equals(request))
            throw new IdempotencyConflictException(
                "Idempotency key already used with a different request");
        try {
            return persistence.get(entry.orderId());
        } catch (OrderNotFoundException ex) {
            throw new IdempotencyConflictException(
                "Order associated with this idempotency key no longer exists");
        }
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
