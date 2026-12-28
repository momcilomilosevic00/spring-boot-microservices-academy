package com.academy.order.idempotency;
import java.time.Duration;
import jakarta.validation.constraints.*;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;
@Validated
@ConfigurationProperties("app.idempotency")
public record IdempotencyProperties(@NotNull Duration ttl,
        @Min(1) @Max(1000) int batchSize,
        @Min(1) @Max(100) int maxBatches,
        @NotNull Duration cleanupDelay) {
    public IdempotencyProperties {
        if (ttl == null || ttl.compareTo(Duration.ofSeconds(1)) < 0
                || ttl.compareTo(Duration.ofDays(30)) > 0)
            throw new IllegalArgumentException("TTL must be 1s to 30d");
        if (cleanupDelay == null || cleanupDelay.compareTo(Duration.ofSeconds(1)) < 0)
            throw new IllegalArgumentException("Cleanup delay must be >= 1s");
    }
}
