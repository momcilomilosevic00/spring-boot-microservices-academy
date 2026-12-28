package com.academy.order;

import com.academy.order.dto.*;
import com.academy.order.entity.*;
import com.academy.order.exception.*;
import com.academy.order.idempotency.*;
import com.academy.order.repository.OrderRepository;
import com.academy.order.service.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import java.net.URI;
import java.net.http.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.*;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.*;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.config.ScheduledTaskHolder;
import org.springframework.transaction.*;
import org.springframework.transaction.support.TransactionTemplate;
import jakarta.persistence.EntityManager;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,
 properties={"app.idempotency.ttl=PT10S","app.idempotency.batch-size=2",
   "app.idempotency.max-batches=2","app.idempotency.cleanup-delay=PT1H"})
@Import(PostgresLabTest.ClockConfig.class)
class PostgresLabTest extends DatabaseTestSupport {
    static final Instant START=Instant.parse("2026-01-01T00:00:00Z");
    static final class MutableClock extends Clock {
        final AtomicReference<Instant> time=new AtomicReference<>(START);
        public ZoneId getZone(){return ZoneOffset.UTC;}
        public Clock withZone(ZoneId z){return Clock.fixed(instant(),z);}
        public Instant instant(){return time.get();}
    }
    @TestConfiguration
    static class ClockConfig {
        @Bean @Primary MutableClock testClock(){return new MutableClock();}
    }
    @Autowired OrderService service;
    @Autowired OrderPersistenceService persistence;
    @Autowired DurableIdempotencyService durable;
    @Autowired IdempotencyRepository keys;
    @Autowired OrderRepository orders;
    @Autowired IdempotencyCleanup cleanup;
    @Autowired MutableClock clock;
    @Autowired PlatformTransactionManager manager;
    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager em;
    @Autowired ScheduledTaskHolder tasks;
    @Autowired OptimisticOrderAdder optimisticAdder;
    @LocalServerPort int port;
    TransactionTemplate tx;
    static CreateOrderRequest req(int q){
        return new CreateOrderRequest(List.of(new CreateOrderItemRequest("Laptop",q)));
    }
    long count(String table){return jdbc.queryForObject("select count(*) from "+table,Long.class);}
    @BeforeEach void reset(){
        jdbc.update("delete from idempotency_keys");
        jdbc.update("delete from order_items");
        jdbc.update("delete from orders");
        clock.time.set(START);
        tx=new TransactionTemplate(manager);
        tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }
    @Test void migrationsAndAtomicReplay() {
        assertEquals(3,count("databasechangelog"));
        assertFalse(jdbc.queryForObject("select locked from databasechangeloglock",Boolean.class));
        var order=service.createOrder("key",req(2));
        assertEquals(1,count("orders"));assertEquals(1,count("idempotency_keys"));
        assertEquals(order.id(),service.createOrder("key",req(2)).id());
        assertThrows(IdempotencyConflictException.class,()->service.createOrder("key",req(3)));
        assertEquals(2,service.getOrderById(order.id()).items().getFirst().quantity());
        var itemId=order.items().getFirst().id();
        service.patchItem(order.id(),itemId,new PatchOrderItemRequest(null,5));
        assertEquals(5,service.createOrder("key",req(2)).items().getFirst().quantity());
        service.deleteOrder(order.id());
        assertThrows(IdempotencyConflictException.class,()->service.createOrder("key",req(2)));
        assertEquals(1,count("idempotency_keys"));
        System.out.println("atomic/replay/patch/delete: passed");
    }
    @Test void loserCommitRollsBackOrderAndSequenceIsNotTransactional() {
        var first=service.createOrder("dup",req(1));
        var lostId=new AtomicReference<Long>();
        RuntimeException ex=assertThrows(RuntimeException.class,()->tx.execute(s->{
            var loser=persistence.create(req(1));lostId.set(loser.id());
            keys.save(new IdempotencyEntry("dup",RequestFingerprint.hash(req(1)),
                loser.id(),START.plusSeconds(10)));
            return loser;
        }));
        assertTrue(DatabaseErrors.unique(ex,"pk_idempotency_keys"),ex.toString());
        assertEquals(1,count("orders"));assertEquals(1,count("idempotency_keys"));
        assertEquals(first.id(),service.createOrder("dup",req(1)).id());
        assertFalse(orders.existsById(lostId.get()));
        assertNotEquals(lostId.get(),service.createOrder("new",req(1)).id());
        System.out.println("duplicate SQLSTATE 23505; rolled back ID "+lostId.get());
    }
    @Test void concurrentTwentySameKeyAndDifferentPayload() throws Exception {
        try(var pool=Executors.newFixedThreadPool(20)){
            var ready=new CountDownLatch(20);var go=new CountDownLatch(1);
            List<Future<Long>> futures=new ArrayList<>();
            for(int i=0;i<20;i++) futures.add(pool.submit(()->{
                ready.countDown();assertTrue(go.await(10,TimeUnit.SECONDS));
                return service.createOrder("race",req(2)).id();
            }));
            assertTrue(ready.await(10,TimeUnit.SECONDS));go.countDown();
            Set<Long> ids=new HashSet<>();
            for(var f:futures)ids.add(f.get(30,TimeUnit.SECONDS));
            assertEquals(1,ids.size());
            assertEquals(1,count("orders"));assertEquals(1,count("idempotency_keys"));
            assertThrows(IdempotencyConflictException.class,()->service.createOrder("race",req(3)));
            System.out.println("20 concurrent requests: one committed order "+ids);
        }
    }
    @Test void ttlBoundaryAndReuse() {
        long first=service.createOrder("ttl",req(1)).id();
        clock.time.set(START.plusSeconds(10).minusNanos(1000));
        assertEquals(first,service.createOrder("ttl",req(1)).id());
        clock.time.set(START.plusSeconds(10));
        long next=service.createOrder("ttl",req(2)).id();
        assertNotEquals(first,next);assertEquals(2,count("orders"));
        assertEquals(1,count("idempotency_keys"));
        assertEquals(0,tx.execute(s->keys.deleteExpired("ttl",START.plusSeconds(10))).intValue());
        System.out.println("TTL before/equal boundary; stale deletion protects replacement");
    }
    @Test void cleanupBoundedCutoffAndScheduling() {
        assertFalse(tasks.getScheduledTasks().isEmpty());
        for(int i=0;i<5;i++)service.createOrder("expired"+i,req(1));
        clock.time.set(START.plusSeconds(10));
        service.createOrder("fresh",req(1));
        assertEquals(4,cleanup.cleanup());assertEquals(2,count("idempotency_keys"));
        assertEquals(1,cleanup.cleanup());assertEquals(1,count("idempotency_keys"));
        assertTrue(keys.existsById("fresh"));assertEquals(6,count("orders"));
        System.out.println("cleanup batches 2+2 then 1; fresh retained");
    }
    @Test void readCommittedLostUpdateAndParentVersionConflict() throws Exception {
        var order=service.createOrder("lost",req(2));long item=order.items().getFirst().id();
        try(var pool=Executors.newFixedThreadPool(2)){
            var read=new CyclicBarrier(2);
            Callable<Void> unsafe=()->tx.execute(s->{
                int q=jdbc.queryForObject("select quantity from order_items where id=?",Integer.class,item);
                await(read);
                jdbc.update("update order_items set quantity=? where id=?",q+1,item);
                return null;
            });
            var a=pool.submit(unsafe);var b=pool.submit(unsafe);
            a.get(20,TimeUnit.SECONDS);b.get(20,TimeUnit.SECONDS);
            assertEquals(3,service.getOrderById(order.id()).items().getFirst().quantity());
            var both=new CyclicBarrier(2);
            Callable<Boolean> safe=()->{
                try{
                    tx.execute(s->{
                        var entity=orders.findById(order.id()).orElseThrow();
                        entity.addItem(new OrderItemEntity("Laptop",1));
                        await(both);
                        orders.flush();return null;
                    });return true;
                }catch(OptimisticLockingFailureException ex){return false;}
            };
            var x=pool.submit(safe);var y=pool.submit(safe);
            assertNotEquals(x.get(20,TimeUnit.SECONDS),y.get(20,TimeUnit.SECONDS));
            assertEquals(4,service.getOrderById(order.id()).items().getFirst().quantity());
            optimisticAdder.add(order.id(),new CreateOrderItemRequest("Laptop",1));
            assertEquals(5,service.getOrderById(order.id()).items().getFirst().quantity());
            System.out.println("lost update 2->3; optimistic loser rejected; fresh add ->5");
        }
    }
    static void await(CyclicBarrier b){
        try{b.await(15,TimeUnit.SECONDS);}catch(Exception ex){throw new IllegalStateException(ex);}
    }
    @Test void pessimisticSerializationAndReconciliation() throws Exception {
        var order=service.createOrder("lock",req(2));
        long item=order.items().getFirst().id();
        try(var pool=Executors.newFixedThreadPool(2)){
            var go=new CountDownLatch(1);
            Callable<OrderResponse> add=()->{go.await();return service.addItem(order.id(),new CreateOrderItemRequest("Laptop",1));};
            var a=pool.submit(add);var b=pool.submit(add);go.countDown();
            a.get(15,TimeUnit.SECONDS);b.get(15,TimeUnit.SECONDS);
        }
        var current=service.getOrderById(order.id());
        assertEquals(4,current.items().getFirst().quantity());
        long version=orders.findById(order.id()).orElseThrow().getVersion();
        service.updateOrder(order.id(),new UpdateOrderRequest(req(4).items()));
        assertEquals(version,orders.findById(order.id()).orElseThrow().getVersion());
        var replaced=service.updateOrder(order.id(),new UpdateOrderRequest(req(5).items()));
        assertEquals(item,replaced.items().getFirst().id());
        assertEquals(5,replaced.items().getFirst().quantity());
        System.out.println("parent lock serialized additions; replacement preserved ID; no-op version unchanged");
    }
    @Test void duplicateProductConstraintAndDestructiveReplacement() {
        var order=service.createOrder("unique",req(2));
        RuntimeException ex=assertThrows(RuntimeException.class,()->tx.execute(s->{
            jdbc.update("insert into order_items(id,order_id,product,quantity) values(nextval('order_item_sequence'),?,?,?)",
                order.id(),"Laptop",3);return null;
        }));
        assertTrue(DatabaseErrors.unique(ex,"uq_items_order_product"));
        // Insert before deferred delete models the dangerous flush ordering.
        assertEquals(1,count("order_items"));
        assertEquals(2,service.getOrderById(order.id()).items().getFirst().quantity());
        System.out.println("duplicate product SQLSTATE 23505; original row preserved");
    }
    @Test void httpCreateConflictValidationAndPatch() throws Exception {
        var http=HttpClient.newHttpClient();
        var uri=URI.create("http://localhost:"+port+"/api/orders");
        HttpRequest create=HttpRequest.newBuilder(uri)
            .header("Content-Type","application/json").header("Idempotency-Key","http")
            .POST(HttpRequest.BodyPublishers.ofString("{\"items\":[{\"product\":\"Laptop\",\"quantity\":2}]}")).build();
        var response=http.send(create,HttpResponse.BodyHandlers.ofString());
        assertEquals(201,response.statusCode(),response.body());
        var replay=http.send(create,HttpResponse.BodyHandlers.ofString());
        assertEquals(response.body(),replay.body());
        var conflict=http.send(HttpRequest.newBuilder(uri)
            .header("Content-Type","application/json").header("Idempotency-Key","http")
            .POST(HttpRequest.BodyPublishers.ofString("{\"items\":[{\"product\":\"Laptop\",\"quantity\":3}]}")).build(),
            HttpResponse.BodyHandlers.ofString());
        assertEquals(409,conflict.statusCode(),conflict.body());
        var bad=http.send(HttpRequest.newBuilder(uri)
            .header("Content-Type","application/json")
            .POST(HttpRequest.BodyPublishers.ofString("{}")).build(),HttpResponse.BodyHandlers.ofString());
        assertEquals(400,bad.statusCode());
        assertEquals(1,count("orders"));
    }

    @Test void actualOptimisticRetryRereadsInNewTransaction() throws Exception {
        var order=service.createOrder("retry",req(2));
        var barrier=new CyclicBarrier(2);
        var finds=new java.util.concurrent.atomic.AtomicInteger();
        OrderRepository coordinated=(OrderRepository)java.lang.reflect.Proxy.newProxyInstance(
            OrderRepository.class.getClassLoader(),new Class<?>[]{OrderRepository.class},
            (proxy,method,args)->{
                try{
                    var value=method.invoke(orders,args);
                    if(method.getName().equals("findById") && finds.incrementAndGet()<=2){
                        ((Optional<OrderEntity>)value).orElseThrow().getItems();
                        await(barrier);
                    }
                    return value;
                } catch(java.lang.reflect.InvocationTargetException ex){throw ex.getCause();}
            });
        var adder=new OptimisticOrderAdder(coordinated,manager);
        try(var pool=Executors.newFixedThreadPool(2)){
            Callable<OrderResponse> add=()->adder.add(order.id(),new CreateOrderItemRequest("Laptop",1));
            var a=pool.submit(add);var b=pool.submit(add);
            a.get(20,TimeUnit.SECONDS);b.get(20,TimeUnit.SECONDS);
        }
        assertEquals(3,finds.get());
        assertEquals(4,service.getOrderById(order.id()).items().getFirst().quantity());
        System.out.println("actual optimistic retry: 3 fresh loads for 2 committed additions");
    }
    @Test void twoCleanupWorkersAndLockedParentTimeout() throws Exception {
        for(int i=0;i<8;i++)service.createOrder("worker"+i,req(1));
        clock.time.set(START.plusSeconds(10));
        try(var pool=Executors.newFixedThreadPool(2)){
            var go=new CountDownLatch(1);
            Callable<Integer> run=()->{go.await();return cleanup.cleanup();};
            var a=pool.submit(run);var b=pool.submit(run);go.countDown();
            int removed=a.get(20,TimeUnit.SECONDS)+b.get(20,TimeUnit.SECONDS);
            assertTrue(removed<=8);
            assertEquals(8-removed,count("idempotency_keys"));
            while(cleanup.cleanup()>0) {}
            assertEquals(0,count("idempotency_keys"));
            assertEquals(8,count("orders"));
            var order=persistence.create(req(1));
            var locked=new CountDownLatch(1);var release=new CountDownLatch(1);
            var holder=pool.submit(()->tx.execute(s->{
                orders.lockById(order.id()).orElseThrow();locked.countDown();
                try{assertTrue(release.await(15,TimeUnit.SECONDS));}
                catch(InterruptedException ex){throw new IllegalStateException(ex);}
                return null;
            }));
            try {
                assertTrue(locked.await(10,TimeUnit.SECONDS));
                var ex=assertThrows(org.springframework.dao.PessimisticLockingFailureException.class,
                    ()->tx.execute(s->{
                        jdbc.execute("SET LOCAL lock_timeout = '150ms'");
                        orders.lockById(order.id()).orElseThrow();return null;
                    }));
                boolean state=false;
                for(Throwable t=ex;t!=null;t=t.getCause())
                    if(t instanceof java.sql.SQLException sql && "55P03".equals(sql.getSQLState())) state=true;
                assertTrue(state,ex.toString());
            }finally{release.countDown();}
            holder.get(10,TimeUnit.SECONDS);
            service.addItem(order.id(),new CreateOrderItemRequest("Laptop",1));
            assertEquals(2,service.getOrderById(order.id()).items().getFirst().quantity());
            System.out.println("two cleanup workers: "+removed+" deleted in bounded first runs; lock timeout SQLSTATE 55P03");
        }
    }
    @Test void optimisticConflictAdviceMaps409(){
        var advice=new GlobalRestExceptionHandler();
        assertEquals(409,advice.optimisticConflict(
            new org.springframework.dao.OptimisticLockingFailureException("lab")).getStatus());
    }
    @Test void concurrentDifferentPayloadKeepsWinner() throws Exception {
        var barrier=new CyclicBarrier(2);
        try(var pool=Executors.newFixedThreadPool(2)){
            Callable<Integer> one=()->{await(barrier);try{return service.createOrder("different",req(1)).items().getFirst().quantity();}
                catch(IdempotencyConflictException ex){return 0;}};
            Callable<Integer> two=()->{await(barrier);try{return service.createOrder("different",req(2)).items().getFirst().quantity();}
                catch(IdempotencyConflictException ex){return 0;}};
            var a=pool.submit(one);var b=pool.submit(two);
            int x=a.get(20,TimeUnit.SECONDS), y=b.get(20,TimeUnit.SECONDS);
            assertTrue((x==1 && y==0)||(x==0 && y==2));
            assertEquals(1,count("orders"));assertEquals(1,count("idempotency_keys"));
            assertEquals(x+y,jdbc.queryForObject("select quantity from order_items",Integer.class));
            System.out.println("concurrent different payload: exactly one winner; original quantity "+(x+y));
        }
    }

    @Test void schemaCatalogAndExplain() {
        var names=jdbc.queryForList("""
            select conname from pg_constraint where conrelid in
            ('orders'::regclass,'order_items'::regclass,'idempotency_keys'::regclass)
            """,String.class);
        assertTrue(names.containsAll(List.of("pk_orders","pk_order_items","pk_idempotency_keys",
            "fk_items_order","chk_items_quantity","uq_items_order_product","chk_fingerprint_length")));
        var increments=jdbc.queryForList("""
            select increment_by from pg_sequences
            where sequencename in ('order_sequence','order_item_sequence')
            """,Long.class);
        assertEquals(List.of(50L,50L),increments);
        var idx=jdbc.queryForObject("select count(*) from pg_indexes where indexname='idx_idempotency_expiry'",Long.class);
        assertEquals(1L,idx);
        var plan=jdbc.queryForList("""
            explain select request_key from idempotency_keys
            where expires_at <= current_timestamp
            order by expires_at,request_key limit 100
            """,String.class);
        assertFalse(plan.isEmpty());
        System.out.println("catalog: "+names+"; sequence increments "+increments+"; EXPLAIN "+plan);
    }
    @Test void concurrentExpiredReuseAndProductInsert() throws Exception {
        long initial=service.createOrder("expiredRace",req(1)).id();
        clock.time.set(START.plusSeconds(10));
        try(var pool=Executors.newFixedThreadPool(2)){
            var go=new CyclicBarrier(2);
            Callable<Long> same=()->{await(go);return service.createOrder("expiredRace",req(2)).id();};
            var a=pool.submit(same);var b=pool.submit(same);
            long x=a.get(20,TimeUnit.SECONDS),y=b.get(20,TimeUnit.SECONDS);
            assertEquals(x,y);assertNotEquals(initial,x);
            assertEquals(2,count("orders"));assertEquals(1,count("idempotency_keys"));
            var productGo=new CyclicBarrier(2);
            Callable<Boolean> insert=()->{
                try{
                    tx.execute(s->{
                        await(productGo);
                        jdbc.update("""
                            insert into order_items(id,order_id,product,quantity)
                            values(nextval('order_item_sequence'),?,'Mouse',1)
                            """,x);return null;
                    });return true;
                }catch(RuntimeException ex){
                    if(DatabaseErrors.unique(ex,"uq_items_order_product"))return false;
                    throw ex;
                }
            };
            var c=pool.submit(insert);var d=pool.submit(insert);
            assertNotEquals(c.get(20,TimeUnit.SECONDS),d.get(20,TimeUnit.SECONDS));
            assertEquals(1L,jdbc.queryForObject("select count(*) from order_items where order_id=? and product='Mouse'",Long.class,x));
            System.out.println("expired key race: one replacement; concurrent direct product inserts: one winner");
        }
    }
    @Test void hibernateInsertBeforeEntityDeleteFails() throws Exception {
        var order=service.createOrder("unsafeReplace",req(2));
        var itemId=order.items().getFirst().id();
        var setOrder=OrderItemEntity.class.getDeclaredMethod("setOrder",OrderEntity.class);
        setOrder.setAccessible(true); // test-only bypass; never expose in business code
        RuntimeException failure=assertThrows(RuntimeException.class,()->tx.execute(s->{
            var old=em.find(OrderItemEntity.class,itemId);
            var next=new OrderItemEntity("Laptop",5);
            try{setOrder.invoke(next,em.getReference(OrderEntity.class,order.id()));}
            catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
            em.remove(old);
            em.persist(next);
            em.flush();
            return null;
        }));
        assertTrue(DatabaseErrors.unique(failure,"uq_items_order_product"),failure.toString());
        assertEquals(itemId,service.getOrderById(order.id()).items().getFirst().id());
        var reconciled=service.updateOrder(order.id(),new UpdateOrderRequest(req(5).items()));
        assertEquals(itemId,reconciled.items().getFirst().id());
        assertEquals(5,reconciled.items().getFirst().quantity());
        System.out.println("Hibernate INSERT before entity DELETE: 23505; reconciliation preserved item "+itemId);
    }
}
