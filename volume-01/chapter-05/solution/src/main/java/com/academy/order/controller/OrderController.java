package com.academy.order.controller;

import com.academy.order.dto.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import com.academy.order.service.OrderService;
import com.academy.order.service.ServiceStatusService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/orders")
public class OrderController {
    private final OrderService orderService;
    private final ServiceStatusService serviceStatusService;

    public OrderController(OrderService orderService,
            ServiceStatusService serviceStatusService) {
        this.orderService = orderService;
        this.serviceStatusService = serviceStatusService;
    }

    @GetMapping("/hello")
    public String hello() {
        return "Order Service is running!";
    }

    @GetMapping("/sample")
    public OrderResponse getOrder() {
        return orderService.getOrder();
    }

    @GetMapping("/info")
    public ServiceStatusResponse getInfo() {
        return serviceStatusService.getServiceStatus();
    }

    @PostMapping
    public ResponseEntity<OrderResponse> createOrder(
            @RequestHeader("Idempotency-Key")
            @NotBlank @Size(max = 128) String idempotencyKey,
            @Valid @RequestBody CreateOrderRequest request) {
        OrderResponse response =
            orderService.createOrder(idempotencyKey, request);
        return ResponseEntity.created(
            URI.create("/api/orders/" + response.id()))
            .body(response);
    }

    @GetMapping("/{id}")
    public OrderResponse getOrderById(@PathVariable Long id) {
        return orderService.getOrderById(id);
    }

    @GetMapping
    public List<OrderResponse> getAllOrders() {
        return orderService.getAllOrders();
    }

    @PutMapping("/{id}")
    public OrderResponse updateOrder(@PathVariable Long id,
            @Valid @RequestBody UpdateOrderRequest request) {
        return orderService.updateOrder(id, request);
    }

    @PostMapping("/{id}/items")
    public OrderResponse addItem(@PathVariable Long id,
            @Valid @RequestBody CreateOrderItemRequest request) {
        return orderService.addItem(id, request);
    }

    @PatchMapping("/{id}/items/{itemId}")
    public OrderResponse patchItem(@PathVariable Long id,
            @PathVariable Long itemId,
            @Valid @RequestBody PatchOrderItemRequest request) {
        return orderService.patchItem(id, itemId, request);
    }

    @DeleteMapping("/{id}/items/{itemId}")
    public ResponseEntity<Void> removeItem(@PathVariable Long id,
            @PathVariable Long itemId) {
        orderService.removeItem(id, itemId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteOrder(@PathVariable Long id) {
        orderService.deleteOrder(id);
        return ResponseEntity.noContent().build();
    }
}
