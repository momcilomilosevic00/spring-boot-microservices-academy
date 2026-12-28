package com.academy.order;

import com.academy.order.entity.*;
import com.academy.order.idempotency.DatabaseErrors;
import com.academy.order.repository.OrderRepository;
import jakarta.persistence.*;
import java.util.List;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.postgresql.util.PSQLException;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class OrderJpaTest extends DatabaseTestSupport {
    @Autowired OrderRepository repository;
    @Autowired EntityManager em;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager manager;

    private OrderEntity make(String product) {
        return new OrderEntity(List.of(new OrderItemEntity(product, 2)));
    }
    @Test void persistedRowsCanBeReloaded() {
        var order = repository.saveAndFlush(make("Laptop"));
        var id = order.getId();
        em.clear();
        var reloaded = repository.findById(id).orElseThrow();
        assertNotSame(order, reloaded);
        assertEquals(2, reloaded.getItems().getFirst().getQuantity());
        assertEquals(id, reloaded.getItems().getFirst().getOrder().getId());
    }
    @Test void orphanRemovalAndParentDelete() {
        var order = make("Laptop");
        var mouse = new OrderItemEntity("Mouse", 1);
        order.addItem(mouse);
        repository.saveAndFlush(order);
        long id = order.getId(), itemId = mouse.getId();
        order.removeItem(mouse);
        em.flush();
        em.clear();
        assertNull(em.find(OrderItemEntity.class, itemId));
        var fresh = em.find(OrderEntity.class, id);
        assertEquals(1, fresh.getItems().size());
        repository.delete(fresh);
        em.flush();
        em.clear();
        assertNull(em.find(OrderEntity.class, id));
        assertEquals(0L, jdbc.queryForObject(
            "select count(*) from order_items where order_id=?", Long.class, id));
    }
    @Test void duplicateNameIsDatabaseConstraint() {
        var order = repository.saveAndFlush(make("Laptop"));
        em.clear();
        // Bypass aggregate intentionally. Do not query after failed flush.
        var ex = assertThrows(RuntimeException.class, () ->
            em.createNativeQuery("""
                insert into order_items(id, order_id, product, quantity)
                values(nextval('order_item_sequence'), :id, 'Laptop', 1)
                """).setParameter("id", order.getId()).executeUpdate());
        assertTrue(DatabaseErrors.unique(ex, "uq_items_order_product"), ex.toString());
    }
    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void checkConstraintRollsBack() {
        var attemptedId = new AtomicReference<Long>();
        var tx = new TransactionTemplate(manager);
        var ex = assertThrows(RuntimeException.class, () -> tx.executeWithoutResult(s -> {
            var order = repository.saveAndFlush(make("Laptop"));
            attemptedId.set(order.getId());
            em.createNativeQuery("""
                insert into order_items(id, order_id, product, quantity)
                values(nextval('order_item_sequence'), :id, 'Invalid', 0)
                """).setParameter("id", order.getId()).executeUpdate();
        }));
        PSQLException violation = null;
        for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
            if (cause instanceof PSQLException pg) { violation = pg; break; }
        }
        assertNotNull(violation);
        assertEquals("23514", violation.getSQLState());
        assertNotNull(violation.getServerErrorMessage());
        assertEquals("chk_items_quantity", violation.getServerErrorMessage().getConstraint());
        assertNotNull(attemptedId.get());
        // TransactionTemplate has already rolled back. JDBC reads committed state.
        assertEquals(0L, jdbc.queryForObject(
            "select count(*) from orders where id=?", Long.class, attemptedId.get()));
        assertEquals(0L, jdbc.queryForObject(
            "select count(*) from order_items where order_id=?", Long.class, attemptedId.get()));
    }
    @Test void directEntityManagerIdentity() {
        var order = make("Laptop");
        em.persist(order);
        em.flush();
        assertSame(order, em.find(OrderEntity.class, order.getId()));
        em.clear();
        assertNotSame(order, em.find(OrderEntity.class, order.getId()));
    }
    @Test void nPlusOneRegression() {
        // Clear any committed fixture rows from previous classes inside this test's rollback.
        jdbc.update("delete from idempotency_keys");
        jdbc.update("delete from order_items");
        jdbc.update("delete from orders");
        for (int i = 0; i < 3; i++) em.persist(make("Product " + i));
        em.flush();
        em.clear();
        var stats = em.getEntityManagerFactory()
            .unwrap(SessionFactory.class).getStatistics();
        stats.clear();
        var lazy = repository.findAll();
        assertEquals(3, lazy.size());
        lazy.forEach(order -> assertEquals(1, order.getItems().size()));
        assertEquals(4L, stats.getPrepareStatementCount());
        em.clear();
        stats.clear();
        var fetched = repository.findAllWithItems();
        assertEquals(3, fetched.size());
        fetched.forEach(order -> assertEquals(1, order.getItems().size()));
        assertEquals(1L, stats.getPrepareStatementCount());
        System.out.println("N+1: lazy=4, fetched=1");
    }
}
