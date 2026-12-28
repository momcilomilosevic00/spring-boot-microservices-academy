package com.academy.order.lab;
import org.springframework.data.jpa.repository.*;
public interface IdentityProbeRepository extends JpaRepository<IdentityProbe, Long> {
    @Modifying(clearAutomatically = true)
    @Query("delete from IdentityProbe")
    int clearWithoutFlush();

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from IdentityProbe")
    int clearWithFlush();
}
