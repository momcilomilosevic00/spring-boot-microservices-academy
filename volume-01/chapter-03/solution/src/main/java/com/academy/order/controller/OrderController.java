package com.academy.order.controller;

import com.academy.order.dto.*;
import jakarta.validation.Valid;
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
            @Valid @RequestBody CreateOrderRequest request) {
        OrderResponse response = orderService.createOrder(request);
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

    @PatchMapping("/{id}")
    public OrderResponse patchOrder(@PathVariable Long id,
            @Valid @RequestBody PatchOrderRequest request) {
        return orderService.patchOrder(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteOrder(@PathVariable Long id) {
        orderService.deleteOrder(id);
        return ResponseEntity.noContent().build();
    }
}
