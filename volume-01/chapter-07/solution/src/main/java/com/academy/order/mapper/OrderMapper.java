package com.academy.order.mapper;
import com.academy.order.dto.*;
import com.academy.order.entity.*;
public final class OrderMapper {
    private OrderMapper() {}
    public static OrderResponse toResponse(OrderEntity order) {
        return new OrderResponse(order.getId(), order.getItems().stream()
            .map(i -> new OrderItemResponse(i.getId(), i.getProduct(),
                i.getQuantity())).toList(), order.getStatus().name());
    }
}
