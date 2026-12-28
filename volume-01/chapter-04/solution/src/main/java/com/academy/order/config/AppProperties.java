package com.academy.order.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties
    .ConfigurationProperties;
import org.springframework.boot.context.properties.bind
    .DefaultValue;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app")
public record AppProperties(
    @NotBlank String serviceName,
    @NotBlank String version,
    @DefaultValue("100") @Min(1) int maxOrders
) {}
