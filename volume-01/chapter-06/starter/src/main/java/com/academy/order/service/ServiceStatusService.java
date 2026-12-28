// service/ServiceStatusService.java
package com.academy.order.service;

import com.academy.order.config.AppProperties;
import com.academy.order.dto.ServiceStatusResponse;
import org.springframework.stereotype.Service;

@Service
public class ServiceStatusService {
    private final AppProperties appProperties;

    public ServiceStatusService(
            AppProperties appProperties) {
        this.appProperties = appProperties;
    }

    public ServiceStatusResponse getServiceStatus() {
        return new ServiceStatusResponse(
            appProperties.serviceName(),
            appProperties.version(),
            "UP",
            appProperties.maxOrders());
    }
}
