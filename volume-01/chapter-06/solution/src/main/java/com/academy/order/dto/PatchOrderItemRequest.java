package com.academy.order.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PatchOrderItemRequest(
    @Pattern(regexp = "(?s).*\\S.*",
        message = "Product must not be blank")
    @Size(max = 255) String product,
    @Min(1) Integer quantity
) {}
