package com.academy.order.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;

public record PatchOrderItemRequest(
    @Pattern(regexp = "(?s).*\\S.*",
        message = "Product must not be blank")
    String product,
    @Min(1) Integer quantity
) {}
