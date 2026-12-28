package com.academy.order.idempotency;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.*;
import org.springframework.transaction.support.TransactionTemplate;

@Component
public class IdempotencyCleanup {
    private final IdempotencyRepository keys;
    private final Clock clock;
    private final IdempotencyProperties config;
    private final TransactionTemplate tx;
    public IdempotencyCleanup(IdempotencyRepository keys, Clock clock,
            IdempotencyProperties config, PlatformTransactionManager manager) {
        this.keys = keys; this.clock = clock; this.config = config;
        tx = new TransactionTemplate(manager);
        tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }
    @Scheduled(fixedDelayString = "${app.idempotency.cleanup-delay}")
    public void scheduledCleanup() { cleanup(); }
    public int cleanup() {
        var cutoff = clock.instant().truncatedTo(ChronoUnit.MICROS);
        int total = 0;
        for (int i=0; i<config.maxBatches(); i++) {
            int deleted = tx.execute(s -> keys.cleanup(cutoff, config.batchSize()));
            total += deleted;
            if (deleted < config.batchSize()) break;
        }
        return total;
    }
}
