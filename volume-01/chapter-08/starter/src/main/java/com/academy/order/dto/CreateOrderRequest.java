package com.academy.order.dto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;
public record CreateOrderRequest(
    @NotEmpty List<@NotNull @Valid CreateOrderItemRequest> items) {
    public CreateOrderRequest {
        if (items != null)
            items = Collections.unmodifiableList(new ArrayList<>(items));
    }
}
