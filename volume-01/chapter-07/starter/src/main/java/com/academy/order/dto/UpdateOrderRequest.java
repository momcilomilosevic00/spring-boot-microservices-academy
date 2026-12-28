package com.academy.order.dto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;
public record UpdateOrderRequest(
    @NotEmpty List<@NotNull @Valid CreateOrderItemRequest> items) {
    public UpdateOrderRequest {
        if (items != null)
            items = Collections.unmodifiableList(new ArrayList<>(items));
    }
}
