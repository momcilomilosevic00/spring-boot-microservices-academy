package com.academy.order.idempotency;

import com.academy.order.dto.CreateOrderRequest;

public record IdempotencyEntry(
    CreateOrderRequest request,
    Long orderId
) {}
