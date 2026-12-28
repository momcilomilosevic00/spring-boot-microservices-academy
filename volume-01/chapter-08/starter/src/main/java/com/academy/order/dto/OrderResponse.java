package com.academy.order.dto;
import java.util.List;
public record OrderResponse(Long id, List<OrderItemResponse> items,
    String status) {}
