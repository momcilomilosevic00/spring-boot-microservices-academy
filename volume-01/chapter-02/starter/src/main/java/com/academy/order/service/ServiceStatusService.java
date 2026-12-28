// service/ServiceStatusService.java
package com.academy.order.service;

import com.academy.order.dto.ServiceStatusResponse;
import org.springframework.stereotype.Service;

@Service
public class ServiceStatusService {
    public ServiceStatusResponse getServiceStatus() {
        return new ServiceStatusResponse(
            "order-service", "1.0.0", "UP");
    }
}
