package com.academy.order.controller;

import com.academy.order.dto.OrderResponse;
import com.academy.order.dto.ServiceStatusResponse;
import com.academy.order.service.OrderService;
import com.academy.order.service.ServiceStatusService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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
}
