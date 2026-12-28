package com.academy.order;

import com.academy.order.entity.*;
import com.academy.order.exception.OrderRuleException;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OrderEntityTest {
    private OrderEntity order;
    private OrderItemEntity laptop;

    @BeforeEach void setUp() {
        laptop = new OrderItemEntity("Laptop", 2);
        order = new OrderEntity(List.of(laptop));
    }

    @Test void initialStateAndOwner() {
        assertEquals(OrderStatus.CREATED, order.getStatus());
        assertSame(order, laptop.getOrder());
        assertNull(order.getId());
        assertNull(laptop.getId());
    }
    @Test void duplicateProductMerges() {
        var duplicate = new OrderItemEntity("Laptop", 3);
        order.addItem(duplicate);
        assertEquals(1, order.getItems().size());
        assertSame(laptop, order.getItems().getFirst());
        assertEquals(5, laptop.getQuantity());
        assertNull(duplicate.getOrder());
    }
    @Test void sameInstanceIsNoOp() {
        order.addItem(laptop);
        assertEquals(2, laptop.getQuantity());
        assertEquals(1, order.getItems().size());
    }
    @Test void newProductSetsOwner() {
        var mouse = new OrderItemEntity("Mouse", 1);
        order.addItem(mouse);
        assertSame(order, mouse.getOrder());
        assertEquals(2, order.getItems().size());
    }
    @Test void removalClearsOwner() {
        var mouse = new OrderItemEntity("Mouse", 1);
        order.addItem(mouse);
        order.removeItem(mouse);
        assertNull(mouse.getOrder());
        assertEquals(List.of(laptop), order.getItems());
    }
    @Test void lastItemCannotBeRemoved() {
        assertThrows(OrderRuleException.class, () -> order.removeItem(laptop));
        assertSame(order, laptop.getOrder());
        assertEquals(List.of(laptop), order.getItems());
    }
    @Test void illegalConstructionAndQuantity() {
        assertThrows(OrderRuleException.class, () -> new OrderEntity(List.of()));
        assertThrows(OrderRuleException.class, () -> new OrderItemEntity("A", 0));
    }
    @Test void validTransitions() {
        order.confirm();
        order.initiatePayment();
        order.markAsPaid();
        order.ship();
        assertEquals(OrderStatus.SHIPPED, order.getStatus());
    }
    @Test void invalidTransitionAndEditing() {
        assertThrows(OrderRuleException.class, order::ship);
        order.confirm();
        assertThrows(OrderRuleException.class,
            () -> order.addItem(new OrderItemEntity("Mouse", 1)));
        assertEquals(OrderStatus.CONFIRMED, order.getStatus());
    }
    @Test void crossAggregateItemRejected() {
        var another = new OrderEntity(List.of(new OrderItemEntity("A", 1)));
        assertThrows(OrderRuleException.class, () -> another.addItem(laptop));
        assertSame(order, laptop.getOrder());
        assertEquals(1, another.getItems().size());
    }
}
