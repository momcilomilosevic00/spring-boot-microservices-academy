package com.academy.order.dto;

public record OrderResponse(
    Long id,
    String product,
    int quantity,
    String status
) {}
