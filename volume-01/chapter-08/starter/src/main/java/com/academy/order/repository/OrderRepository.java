package com.academy.order.repository;
import com.academy.order.entity.*;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
public interface OrderRepository extends JpaRepository<OrderEntity, Long> {
    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from OrderEntity o where o.id = :id")
    Optional<OrderEntity> lockById(@Param("id") Long id);

    List<OrderEntity> findByStatusOrderByIdAsc(OrderStatus status);

    @Query("select distinct o from OrderEntity o left join fetch o.items order by o.id")
    List<OrderEntity> findAllWithItems();

    @Query("select o from OrderEntity o where o.status = :status")
    List<OrderEntity> byStatus(@Param("status") OrderStatus status);

    @Query(value = "select * from orders where status = :status",
        nativeQuery = true)
    List<OrderEntity> nativeByStatus(@Param("status") String status);
}
