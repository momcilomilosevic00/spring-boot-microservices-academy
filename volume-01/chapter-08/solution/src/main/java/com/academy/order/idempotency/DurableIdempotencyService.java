package com.academy.order.idempotency;
import com.academy.order.dto.*;
import com.academy.order.exception.*;
import com.academy.order.service.OrderPersistenceService;
import com.academy.order.observability.OrderCreated;
import org.springframework.context.ApplicationEventPublisher;
import java.time.*;
import java.time.temporal.ChronoUnit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.*;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class DurableIdempotencyService {
    private final IdempotencyRepository keys;
    private final OrderPersistenceService orders;
    private final Clock clock;
    private final IdempotencyProperties config;
    private final TransactionTemplate tx;
    private final ApplicationEventPublisher events;

    public DurableIdempotencyService(IdempotencyRepository keys,
            OrderPersistenceService orders, Clock clock,
            IdempotencyProperties config, PlatformTransactionManager manager,
            ApplicationEventPublisher events) {
        this.events = events;
        this.keys = keys; this.orders = orders;
        this.clock = clock; this.config = config;
        tx = new TransactionTemplate(manager);
        tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public OrderResponse create(String key, CreateOrderRequest input) {
        if (key == null || key.isBlank() || key.length() > 128
                || key.indexOf(0) >= 0 || !java.nio.charset.StandardCharsets.UTF_8
                    .newEncoder().canEncode(key))
            throw new IllegalArgumentException("Invalid idempotency key");
        var request = RequestFingerprint.normalize(input);
        var fingerprint = RequestFingerprint.hash(request);
        for (int attempt = 0; attempt < 5; attempt++) {
            try {
                OrderResponse result = tx.execute(status -> {
                    Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
                    var entry = keys.findById(key).orElse(null);
                    if (entry != null) {
                        if (entry.expiresAt().isAfter(now)) {
                            if (!entry.fingerprint().equals(fingerprint))
                                throw new IdempotencyConflictException(
                                    "Idempotency key already used with a different request");
                            try { return orders.get(entry.orderId()); }
                            catch (OrderNotFoundException ex) {
                                throw new IdempotencyConflictException(
                                    "Order associated with this key no longer exists");
                            }
                        }
                        // A competing deletion/reuse may have replaced the row.
                        // If zero rows are deleted, reread in a new transaction.
                        if (keys.deleteExpired(key, now) == 0) return null;
                    }
                    var order = orders.create(request);
                    keys.save(new IdempotencyEntry(key, fingerprint, order.id(),
                        now.plus(config.ttl()).truncatedTo(ChronoUnit.MICROS)));
                    events.publishEvent(new OrderCreated(order.id()));
                    return order; // commit occurs inside execute, not here
                });
                if (result != null) return result;
            } catch (RuntimeException ex) {
                // Only this named duplicate means another creator won.
                if (!DatabaseErrors.unique(ex, "pk_idempotency_keys")) throw ex;
            }
        }
        throw new IdempotencyConflictException("Concurrent key reuse; retry request");
    }
}
