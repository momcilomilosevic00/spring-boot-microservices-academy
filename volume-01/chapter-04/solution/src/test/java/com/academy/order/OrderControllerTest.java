package com.academy.order;
import com.academy.order.controller.OrderController;
import com.academy.order.service.OrderService;
import com.academy.order.service.ServiceStatusService;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class OrderControllerTest {
    @Test
    void delegatesToServiceWithoutSpring() {
        var expected = new com.academy.order.dto.OrderResponse(9L, "Test", 4, "CREATED");
        var service = new OrderService() {
            @Override public com.academy.order.dto.OrderResponse getOrder() {
                return expected;
            }
        };
        var controller = new OrderController(service, new ServiceStatusService(new com.academy.order.config.AppProperties("order-service", "1.0.0", 100)));
        assertSame(expected, controller.getOrder());
    }
}
