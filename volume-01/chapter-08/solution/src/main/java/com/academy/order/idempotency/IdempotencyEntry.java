package com.academy.order.idempotency;
import jakarta.persistence.*;
import java.time.Instant;
import org.springframework.data.domain.Persistable;

@Entity
@Table(name = "idempotency_keys")
public class IdempotencyEntry implements Persistable<String> {
    @Id
    @Column(name = "request_key", length = 128)
    private String key;
    @Column(nullable = false, length = 64)
    private String fingerprint;
    @Column(name = "order_id", nullable = false)
    private Long orderId;
    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;
    @Transient
    private boolean fresh = true;
    protected IdempotencyEntry() {}
    public IdempotencyEntry(String key, String fingerprint,
            Long orderId, Instant expiresAt) {
        this.key = key;
        this.fingerprint = fingerprint;
        this.orderId = orderId;
        this.expiresAt = expiresAt;
    }
    @Override public String getId() { return key; }
    @Override public boolean isNew() { return fresh; }
    @PostPersist @PostLoad
    void markNotNew() { fresh = false; }
    public String fingerprint() { return fingerprint; }
    public Long orderId() { return orderId; }
    public Instant expiresAt() { return expiresAt; }
}
