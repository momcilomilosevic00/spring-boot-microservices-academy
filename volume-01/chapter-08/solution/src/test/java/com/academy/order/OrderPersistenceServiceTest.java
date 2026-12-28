package com.academy.order;

import com.academy.order.dto.*;
import com.academy.order.entity.*;
import com.academy.order.exception.*;
import com.academy.order.repository.OrderRepository;
import com.academy.order.service.OrderPersistenceService;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderPersistenceServiceTest {
    @Mock OrderRepository repository;
    @InjectMocks OrderPersistenceService service;

    @Test void createMapsGeneratedIds() {
        when(repository.saveAndFlush(any(OrderEntity.class)))
            .thenAnswer(invocation -> {
                OrderEntity entity = invocation.getArgument(0);
                ReflectionTestUtils.setField(entity, "id", 42L);
                ReflectionTestUtils.setField(entity.getItems().getFirst(), "id", 99L);
                return entity;
            });
        var result = service.create(new CreateOrderRequest(
            List.of(new CreateOrderItemRequest("Laptop", 2))));
        assertEquals(42L, result.id());
        assertEquals(99L, result.items().getFirst().id());
        assertEquals(2, result.items().getFirst().quantity());
        verify(repository).saveAndFlush(any(OrderEntity.class));
    }
    @Test void missingOrderDoesNotFlush() {
        when(repository.lockById(12L)).thenReturn(Optional.empty());
        assertThrows(OrderNotFoundException.class,
            () -> service.add(12L, new CreateOrderItemRequest("Mouse", 1)));
        verify(repository).lockById(12L);
        verify(repository, never()).flush();
    }
    @Test void invalidAggregateNeverUsesRepository() {
        assertThrows(OrderRuleException.class,
            () -> service.create(new CreateOrderRequest(List.of())));
        verifyNoInteractions(repository);
    }
    @Test void addUsesLockAndFlush() {
        var order = new OrderEntity(List.of(new OrderItemEntity("Laptop", 2)));
        when(repository.lockById(12L)).thenReturn(Optional.of(order));
        var response = service.add(12L, new CreateOrderItemRequest("Laptop", 1));
        assertEquals(3, response.items().getFirst().quantity());
        var sequence = inOrder(repository);
        sequence.verify(repository).lockById(12L);
        sequence.verify(repository).flush();
    }
}
