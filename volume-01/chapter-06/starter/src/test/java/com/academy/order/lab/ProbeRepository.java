package com.academy.order.lab;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
public interface ProbeRepository extends JpaRepository<Probe, Long> {
    List<Probe> findByQuantityGreaterThan(int quantity);
    @Modifying
    @Query("delete from Probe p where p.id = :id")
    int bulkDelete(@Param("id") Long id);
}
