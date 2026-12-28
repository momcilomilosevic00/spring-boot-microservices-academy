package com.academy.order.observability;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class OrderCreationMetrics {
    private static final Logger log =
        LoggerFactory.getLogger(OrderCreationMetrics.class);
    private final Counter created;

    public OrderCreationMetrics(MeterRegistry registry) {
        created = Counter.builder("orders.created")
            .description("Committed new orders through idempotent creation")
            .register(registry);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onCreated(OrderCreated event) {
        created.increment();
        log.atInfo().addKeyValue("event", "order.created")
            .addKeyValue("orderId", event.orderId())
            .log("New order committed");
    }
}
