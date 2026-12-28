// dto/ServiceStatusResponse.java
package com.academy.order.dto;

public record ServiceStatusResponse(
    String serviceName,
    String version,
    String status,
    int maxOrders
) {}
