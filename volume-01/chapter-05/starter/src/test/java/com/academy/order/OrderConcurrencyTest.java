package com.academy.order;

import com.academy.order.dto.*;
import com.academy.order.service.OrderService;
import java.util.concurrent.*;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OrderConcurrencyTest {
    @Test
    void independentPatchesPreserveBothFields() throws Exception {
        var service = new OrderService();
        Long id = service.createOrder("PATCH-1", new CreateOrderRequest("Laptop", 2)).id();
        try (var pool = Executors.newFixedThreadPool(2)) {
            var ready = new CountDownLatch(2);
            var start = new CountDownLatch(1);
            var a = pool.submit(() -> {
                ready.countDown(); start.await();
                return service.patchOrder(id, new PatchOrderRequest("Monitor", null));
            });
            var b = pool.submit(() -> {
                ready.countDown(); start.await();
                return service.patchOrder(id, new PatchOrderRequest(null, 5));
            });
            try {
                assertTrue(ready.await(5, TimeUnit.SECONDS));
            } finally {
                start.countDown();
            }
            a.get(5, TimeUnit.SECONDS);
            b.get(5, TimeUnit.SECONDS);
        }
        var result = service.getOrderById(id);
        assertEquals("Monitor", result.product());
        assertEquals(5, result.quantity());
    }

    @Test
    void concurrentCreatesUseDistinctLocalIds() throws Exception {
        var service = new OrderService();
        try (var pool = Executors.newFixedThreadPool(8)) {
            var jobs = IntStream.range(0, 100)
                .mapToObj(i -> (Callable<Long>) () ->
                    service.createOrder("CREATE-" + i, new CreateOrderRequest("Laptop", 1)).id())
                .toList();
            var results = pool.invokeAll(jobs, 10, TimeUnit.SECONDS);
            var ids = new java.util.HashSet<Long>();
            for (var result : results) ids.add(result.get());
            assertEquals(100, ids.size());
            assertEquals(100, service.getAllOrders().size());
        }
    }
}
