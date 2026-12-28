package com.academy.order.dto;
import jakarta.validation.constraints.*;
public record CreateOrderItemRequest(
    @NotBlank @Size(max = 255) String product, @Min(1) int quantity) {}
