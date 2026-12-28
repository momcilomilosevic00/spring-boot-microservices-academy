package com.academy.order.service;

import com.academy.order.dto.*;
import com.academy.order.exception.OrderNotFoundException;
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
    private final AtomicLong idGenerator = new AtomicLong();

    public OrderResponse getOrder() {
        return new OrderResponse(1L, "Laptop", 2, "CREATED");
    }

    public OrderResponse createOrder(CreateOrderRequest request) {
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
