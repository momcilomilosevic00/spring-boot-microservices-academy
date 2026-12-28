package com.academy.order.service;

import com.academy.order.dto.*;
import com.academy.order.exception.OrderNotFoundException;
import com.academy.order.exception.IdempotencyConflictException;
import com.academy.order.idempotency.IdempotencyEntry;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.stereotype.Service;

@Service
public class OrderService {
    private final Map<Long, OrderResponse> orders =
        new ConcurrentHashMap<>();
    private final Map<String, IdempotencyEntry> idempotencyStore =
        new ConcurrentHashMap<>();
    private final AtomicLong idGenerator = new AtomicLong();

    public OrderResponse getOrder() {
        return new OrderResponse(1L, "Laptop", 2, "CREATED");
    }

    public OrderResponse createOrder(
            String key, CreateOrderRequest request) {
        if (key == null || key.isBlank() || key.length() > 128) {
            throw new IllegalArgumentException("Invalid idempotency key");
        }
        IdempotencyEntry entry = idempotencyStore.computeIfAbsent(
            key, ignored -> {
                OrderResponse order = createNewOrder(request);
                return new IdempotencyEntry(request, order.id());
            });

        if (!entry.request().equals(request)) {
            throw new IdempotencyConflictException(
                "Idempotency key already used with a different request");
        }

        return Optional.ofNullable(orders.get(entry.orderId()))
            .orElseThrow(() -> new IdempotencyConflictException(
                "Order associated with this idempotency key no longer exists"));
    }

    private OrderResponse createNewOrder(CreateOrderRequest request) {
        var order = new OrderResponse(
            idGenerator.incrementAndGet(),
            request.product(), request.quantity(), "CREATED");
        orders.put(order.id(), order);
        return order;
    }

    public OrderResponse getOrderById(Long id) {
        return Optional.ofNullable(orders.get(id))
            .orElseThrow(() -> new OrderNotFoundException(id));
    }

    public List<OrderResponse> getAllOrders() {
        return orders.values().stream()
            .sorted(Comparator.comparingLong(OrderResponse::id))
            .toList();
    }

    public OrderResponse updateOrder(
            Long id, UpdateOrderRequest request) {
        return Optional.ofNullable(
            orders.computeIfPresent(id, (key, old) ->
                new OrderResponse(old.id(), request.product(),
                    request.quantity(), old.status())))
            .orElseThrow(() -> new OrderNotFoundException(id));
    }

    public OrderResponse patchOrder(
            Long id, PatchOrderRequest request) {
        return Optional.ofNullable(
            orders.computeIfPresent(id, (key, old) ->
                new OrderResponse(old.id(),
                    request.product() != null
                        ? request.product() : old.product(),
                    request.quantity() != null
                        ? request.quantity() : old.quantity(),
                    old.status())))
            .orElseThrow(() -> new OrderNotFoundException(id));
    }

    public void deleteOrder(Long id) {
        if (orders.remove(id) == null) {
            throw new OrderNotFoundException(id);
        }
    }
}
