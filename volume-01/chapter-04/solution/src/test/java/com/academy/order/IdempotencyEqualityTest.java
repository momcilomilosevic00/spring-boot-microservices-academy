package com.academy.order;

import com.academy.order.dto.CreateOrderRequest;
import com.academy.order.exception.IdempotencyConflictException;
import com.academy.order.service.OrderService;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class IdempotencyEqualityTest {
    @Test
    void sameHashDoesNotMeanEqualRequest() {
        var a = new CreateOrderRequest("Aa", 2);
        var b = new CreateOrderRequest("BB", 2);
        assertEquals(a.hashCode(), b.hashCode());
        assertNotEquals(a, b);
        var service = new OrderService();
        service.createOrder("KEY", a);
        assertThrows(IdempotencyConflictException.class,
            () -> service.createOrder("KEY", b));
        assertEquals(1, service.getAllOrders().size());
    }
}
