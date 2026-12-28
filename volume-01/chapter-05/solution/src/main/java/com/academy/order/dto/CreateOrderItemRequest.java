package com.academy.order.dto;
import jakarta.validation.constraints.*;
public record CreateOrderItemRequest(
    @NotBlank String product, @Min(1) int quantity) {}
