package com.academy.order.lab;

import com.academy.order.entity.*;
import com.academy.order.repository.OrderRepository;
import com.academy.order.exception.OrderRuleException;
import jakarta.persistence.*;
import java.util.*;
import java.util.function.Supplier;
import org.hibernate.LazyInitializationException;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.*;
import org.springframework.transaction.support.TransactionTemplate;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class PersistenceLabTest {
    @Autowired ProbeRepository probes;
    @Autowired IdentityProbeRepository identities;
    @Autowired AssignedProbeRepository assigned;
    @Autowired OrderRepository orders;
    @Autowired EntityManager em;
    @Autowired EntityManagerFactory emf;
    @Autowired PlatformTransactionManager manager;
    @Autowired JdbcTemplate jdbc;
    @Autowired TransactionExercises exercises;
    TransactionTemplate tx;
    Statistics stats;

    @TestConfiguration
    static class Beans {
        @Bean TransactionExercises.Inner inner(ProbeRepository probes) {
            return new TransactionExercises.Inner(probes);
        }
        @Bean TransactionExercises exercises(ProbeRepository probes,
                TransactionExercises.Inner inner) {
            return new TransactionExercises(probes, inner);
        }
    }

    @BeforeEach
    void setup() {
        tx = new TransactionTemplate(manager);
        stats = emf.unwrap(SessionFactory.class).getStatistics();
        orders.deleteAll();
        probes.deleteAll();
        identities.deleteAll();
        assigned.deleteAll();
    }

    private <T> T inTx(Supplier<T> work) {
        return tx.execute(status -> work.get());
    }
    private Long seed() { return probes.save(new Probe(2)).getId(); }
    private int quantity(Long id) {
        return jdbc.queryForObject(
            "select quantity from lab_probe where id = ?", Integer.class, id);
    }
    private void evidence(String lab, String result) {
        System.out.println("LAB " + lab + " | " + result);
    }

    @Test
    void persistMergeAndAssignedId() {
        var fresh = new Probe(2);
        assertSame(fresh, probes.save(fresh));
        assertNotNull(fresh.getId());
        fresh.changeQuantity(5);
        inTx(() -> {
            Probe merged = probes.save(fresh);
            assertNotSame(fresh, merged);
            assertTrue(em.contains(merged));
            assertFalse(em.contains(fresh));
            merged.changeQuantity(10);
            return null;
        });
        assertEquals(10, quantity(fresh.getId()));
        assertEquals(5, fresh.getQuantity());
        var a = new AssignedProbe("key");
        assertTrue(a.isNew());
        assertSame(a, assigned.save(a));
        assertFalse(a.isNew());
        assertFalse(assigned.findById("key").orElseThrow().isNew());
        evidence("persist-merge", "same on persist; copy on merge; DB=10; assigned isNew=false");
    }

    @Test
    void generatedIdsAndRollbackGap() {
        Long rolledBackId = tx.execute(status -> {
            Probe p = new Probe(4);
            em.persist(p);
            assertNotNull(p.getId());
            status.setRollbackOnly();
            return p.getId();
        });
        assertFalse(probes.existsById(rolledBackId));
        Long next = seed();
        assertNotEquals(rolledBackId, next);
        inTx(() -> {
            stats.clear();
            var identity = new IdentityProbe(3);
            em.persist(identity);
            assertNotNull(identity.getId());
            assertEquals(1L, stats.getEntityInsertCount());
            return null;
        });
        evidence("ids", "rolled back id=" + rolledBackId +
            ", next id=" + next + "; IDENTITY inserted during persist");
    }

    @Test
    void dirtyCheckingWithoutSaveAndDetached() {
        Long id = seed();
        inTx(() -> { probes.findById(id).orElseThrow().changeQuantity(10); return null; });
        assertEquals(10, quantity(id));
        Probe detached = probes.findById(id).orElseThrow();
        detached.changeQuantity(20);
        assertEquals(10, quantity(id));
        probes.save(detached);
        assertEquals(20, quantity(id));
        evidence("dirty", "managed=10; detached ignored; explicit save=20");
    }

    @Test
    void saveThenExceptionWithAndWithoutOuterBoundary() {
        assertThrows(IllegalStateException.class, exercises::saveThenFail);
        assertEquals(0, probes.count());
        assertThrows(IllegalStateException.class, exercises::repositorySaveThenFail);
        assertEquals(1, probes.count());
        evidence("boundary", "outer rollback=0; repository commit survives=1");
    }

    @Test
    void identityMapOneSelectOneUpdate() {
        Long id = seed();
        inTx(() -> {
            stats.clear();
            Probe first = probes.findById(id).orElseThrow();
            Probe second = probes.findById(id).orElseThrow();
            first.changeQuantity(10);
            assertSame(first, second);
            assertEquals(10, second.getQuantity());
            assertEquals(1L, stats.getPrepareStatementCount());
            return null;
        });
        assertEquals(2L, stats.getPrepareStatementCount());
        assertEquals(10, quantity(id));
        stats.clear();
        Probe a = probes.findById(id).orElseThrow();
        Probe b = probes.findById(id).orElseThrow();
        assertNotSame(a, b);
        a.changeQuantity(20);
        assertEquals(10, b.getQuantity());
        assertEquals(2L, stats.getPrepareStatementCount());
        assertEquals(0L, stats.getEntityUpdateCount());
        assertEquals(10, quantity(id));
        evidence("identity-map", "one select + one update; separate repository transactions produce different objects");
    }

    @Test
    void clearBeforeFlushAndFlushBeforeClear() {
        Long id = seed();
        inTx(() -> {
            Probe p = probes.findById(id).orElseThrow();
            p.changeQuantity(10);
            em.clear();
            assertFalse(em.contains(p));
            assertEquals(2, em.find(Probe.class, id).getQuantity());
            assertEquals(10, p.getQuantity());
            return null;
        });
        assertEquals(2, quantity(id));
        inTx(() -> {
            Probe p = em.find(Probe.class, id);
            p.changeQuantity(10);
            em.flush();
            em.clear();
            assertEquals(10, em.find(Probe.class, id).getQuantity());
            return null;
        });
        assertEquals(10, quantity(id));
        evidence("clear", "before flush=2; flush then clear=10");
    }

    @Test
    void detachAndManagedSave() {
        Long id = seed();
        inTx(() -> {
            Probe p = em.find(Probe.class, id);
            p.changeQuantity(3);
            em.detach(p);
            assertFalse(em.contains(p));
            assertEquals(2, em.find(Probe.class, id).getQuantity());
            return null;
        });
        assertEquals(2, quantity(id));
        inTx(() -> {
            Probe p = em.find(Probe.class, id);
            p.changeQuantity(10);
            assertSame(p, probes.save(p));
            return null;
        });
        assertEquals(10, quantity(id));
        evidence("detach-save", "detach discards pending change; managed save commits 10");
    }

    @Test
    void flushThenRollback() {
        Long id = seed();
        Probe p = tx.execute(status -> {
            Probe managed = em.find(Probe.class, id);
            managed.changeQuantity(10);
            em.flush();
            assertEquals(10, quantity(id)); // same transaction
            status.setRollbackOnly();
            return managed;
        });
        assertEquals(10, p.getQuantity());
        assertEquals(2, quantity(id));
        evidence("rollback", "Java=10; committed DB=2");
    }

    @Test
    void autoFlushVersusCommitAndVisibility() {
        Long id = seed();
        var other = new TransactionTemplate(manager);
        other.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        inTx(() -> {
            Probe p = em.find(Probe.class, id);
            p.changeQuantity(10);
            stats.clear();
            assertEquals(1, probes.findByQuantityGreaterThan(5).size());
            assertEquals(1L, stats.getEntityUpdateCount());
            assertEquals(2, other.execute(status -> quantity(id)).intValue());
            return null;
        });
        assertEquals(10, quantity(id));
        inTx(() -> {
            em.setFlushMode(FlushModeType.COMMIT);
            Probe p = em.find(Probe.class, id);
            p.changeQuantity(20);
            assertEquals(0, probes.findByQuantityGreaterThan(15).size());
            assertEquals(20, p.getQuantity());
            return null;
        });
        assertEquals(20, quantity(id));
        evidence("flush", "AUTO query sees 10, other transaction sees 2; COMMIT query sees no >15, final DB=20");
    }

    @Test
    void selfInvocationRequiredAndRequiresNew() {
        assertThrows(IllegalStateException.class, exercises::selfInvocation);
        assertEquals(1, probes.count());
        probes.deleteAll();
        assertThrows(UnexpectedRollbackException.class, exercises::catchRequired);
        assertEquals(0, probes.count());
        assertThrows(IllegalStateException.class, exercises::outerFailsAfterNew);
        assertEquals(List.of(14), probes.findAll().stream()
            .map(Probe::getQuantity).toList());
        evidence("propagation", "self=1; REQUIRED=0 and UnexpectedRollbackException; REQUIRES_NEW=14");
    }

    @Test
    void bulkDeleteLeavesManagedObjectStale() {
        Long id = seed();
        inTx(() -> {
            Probe p = em.find(Probe.class, id);
            assertEquals(1, probes.bulkDelete(id));
            assertSame(p, em.find(Probe.class, id));
            em.clear();
            assertNull(em.find(Probe.class, id));
            return null;
        });
        assertFalse(probes.existsById(id));
        evidence("bulk-delete", "stale find before clear; absent after clear");
    }

    @Test
    void automaticClearCanDiscardUnrelatedDirtyState() {
        Long id = seed();
        identities.save(new IdentityProbe(1));
        inTx(() -> {
            em.find(Probe.class, id).changeQuantity(10);
            assertEquals(1, identities.clearWithoutFlush());
            return null;
        });
        assertEquals(2, quantity(id));
        identities.save(new IdentityProbe(1));
        inTx(() -> {
            em.find(Probe.class, id).changeQuantity(10);
            assertEquals(1, identities.clearWithFlush());
            return null;
        });
        assertEquals(10, quantity(id));
        evidence("bulk-clear", "unrelated dirty state lost without flush; preserved with flush");
    }

    private OrderEntity order() {
        return new OrderEntity(List.of(new OrderItemEntity("Laptop", 2),
            new OrderItemEntity("Monitor", 3)));
    }

    @Test
    void aggregateCascadeOrphanAndIdentity() {
        var order = orders.saveAndFlush(order());
        Long orderId = order.getId();
        Long laptop = order.getItems().getFirst().getId();
        Long removed = order.getItems().getLast().getId();
        inTx(() -> {
            var loaded = orders.findById(orderId).orElseThrow();
            loaded.replaceItems(List.of(new OrderItemEntity("Laptop", 10),
                new OrderItemEntity("Mouse", 1)));
            em.flush();
            em.clear();
            assertNull(em.find(OrderItemEntity.class, removed));
            var current = em.find(OrderEntity.class, orderId);
            assertEquals(laptop, current.getItems().getFirst().getId());
            assertEquals(10, current.getItems().getFirst().getQuantity());
            return null;
        });
        orders.deleteById(orderId);
        assertEquals(0L, jdbc.queryForObject(
            "select count(*) from order_items where order_id = ?",
            Long.class, orderId));
        evidence("aggregate", "cascade persists; orphan removed; retained ID stable; cascade deletes");
    }

    @Test
    void lazyAndNPlusOne() {
        for (int i=0; i<3; i++) orders.save(order());
        var detached = orders.findAll().getFirst();
        assertThrows(LazyInitializationException.class, detached::getItems);
        inTx(() -> {
            stats.clear();
            var list = orders.findAll();
            list.forEach(o -> assertEquals(2, o.getItems().size()));
            assertEquals(4L, stats.getPrepareStatementCount());
            stats.clear();
            em.clear();
            orders.findAllWithItems().forEach(o ->
                assertEquals(2, o.getItems().size()));
            assertEquals(1L, stats.getPrepareStatementCount());
            return null;
        });
        evidence("fetch", "lazy detached fails; N+1=4; fetch join=1");
    }

    @Test
    void domainRulesAndQueries() {
        var order = order();
        var first = order.getItems().getFirst();
        order.addItem(first);
        order.addItem(new OrderItemEntity("Laptop", 3));
        assertSame(first, order.getItems().getFirst());
        assertEquals(5, first.getQuantity());
        order.removeItem(order.getItems().getLast());
        assertThrows(OrderRuleException.class, () -> order.removeItem(first));
        assertThrows(OrderRuleException.class, order::ship);
        order.confirm();
        orders.saveAndFlush(order);
        assertEquals(1, orders.findByStatusOrderByIdAsc(OrderStatus.CONFIRMED).size());
        assertEquals(1, orders.byStatus(OrderStatus.CONFIRMED).size());
        assertEquals(1, orders.nativeByStatus("CONFIRMED").size());
        assertEquals("CONFIRMED", jdbc.queryForObject(
            "select status from orders where id=?", String.class, order.getId()));
        evidence("domain", "duplicate merged, last item protected, invalid transition blocked; status=CONFIRMED");
    }
}
