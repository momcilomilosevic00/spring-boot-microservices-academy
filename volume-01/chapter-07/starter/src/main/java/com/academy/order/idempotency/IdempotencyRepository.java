package com.academy.order.idempotency;
import java.time.Instant;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface IdempotencyRepository
        extends JpaRepository<IdempotencyEntry, String> {
    @Modifying(clearAutomatically = true)
    @Query("delete from IdempotencyEntry e where e.key = :key "
        + "and e.expiresAt <= :now")
    int deleteExpired(@Param("key") String key, @Param("now") Instant now);

    @Modifying
    @Query(value = """
        DELETE FROM idempotency_keys WHERE request_key IN (
          SELECT request_key FROM idempotency_keys
          WHERE expires_at <= :cutoff
          ORDER BY expires_at, request_key
          LIMIT :batch FOR UPDATE SKIP LOCKED
        )
        """, nativeQuery = true)
    int cleanup(@Param("cutoff") Instant cutoff, @Param("batch") int batch);
}
