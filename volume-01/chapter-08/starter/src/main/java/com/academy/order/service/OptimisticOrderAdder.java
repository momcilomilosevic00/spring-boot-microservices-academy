package com.academy.order.service;
import com.academy.order.dto.*;
import com.academy.order.entity.OrderItemEntity;
import com.academy.order.exception.OrderNotFoundException;
import com.academy.order.mapper.OrderMapper;
import com.academy.order.repository.OrderRepository;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.*;
import org.springframework.transaction.support.TransactionTemplate;

// Teaching alternative, not used by the HTTP endpoint.
@Component
public class OptimisticOrderAdder {
    private final OrderRepository orders;
    private final TransactionTemplate tx;
    public OptimisticOrderAdder(OrderRepository orders,
            PlatformTransactionManager manager) {
        this.orders = orders;
        tx = new TransactionTemplate(manager);
        tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }
    public OrderResponse add(Long id, CreateOrderItemRequest request) {
        for (int attempt = 1; ; attempt++) {
            try {
                return tx.execute(s -> {
                    var order = orders.findById(id)
                        .orElseThrow(() -> new OrderNotFoundException(id));
                    order.addItem(new OrderItemEntity(request.product(), request.quantity()));
                    orders.flush();
                    return OrderMapper.toResponse(order);
                });
            } catch (OptimisticLockingFailureException ex) {
                if (attempt == 3) throw ex;
            }
        }
    }
}
