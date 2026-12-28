package com.academy.order.service;

import com.academy.order.dto.OrderResponse;
import org.springframework.stereotype.Service;

@Service
public class OrderService {
    public OrderResponse getOrder() {
        return new OrderResponse(1L, "Laptop", 2, "CREATED");
    }
}
