package com.academy.order.entity;

import jakarta.persistence.*;
import java.util.*;
import com.academy.order.exception.*;

@Entity
@Table(name = "orders")
public class OrderEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE,
        generator = "order_seq")
    @SequenceGenerator(name = "order_seq",
        sequenceName = "order_sequence", allocationSize = 50)
    private Long id;

    @Version
    private long version;

    @Column(name = "aggregate_change", nullable = false)
    private long aggregateChange;

    // Every actual aggregate mutation updates the parent version at flush.
    private void changed() { aggregateChange = Math.incrementExact(aggregateChange); }
    public long getVersion() { return version; }

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderStatus status;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL,
        orphanRemoval = true)
    @OrderBy("id ASC")
    private List<OrderItemEntity> items = new ArrayList<>();

    protected OrderEntity() {}

    public OrderEntity(List<OrderItemEntity> items) {
        if (items == null || items.isEmpty())
            throw new OrderRuleException("Order must contain an item");
        status = OrderStatus.CREATED;
        items.forEach(this::addItem);
    }

    public Long getId() { return id; }
    public OrderStatus getStatus() { return status; }
    public List<OrderItemEntity> getItems() {
        return List.copyOf(items);
    }

    private void editable() {
        if (status != OrderStatus.CREATED)
            throw new OrderRuleException("Only CREATED orders are editable");
    }

    public void addItem(OrderItemEntity item) {
        editable();
        Objects.requireNonNull(item);
        if (items.contains(item)) return;
        if (item.getOrder() != null)
            throw new OrderRuleException("Item belongs to another order");
        var existing = items.stream().filter(i ->
            i.getProduct().equals(item.getProduct())).findFirst();
        if (existing.isPresent()) {
            var current = existing.get();
            try {
                current.changeQuantity(Math.addExact(
                    current.getQuantity(), item.getQuantity()));
            } catch (ArithmeticException ex) {
                throw new OrderRuleException("Quantity overflow");
            }
        } else {
            items.add(item);
            item.setOrder(this);
        }
        changed();
    }

    private OrderItemEntity findItem(Long id) {
        return items.stream().filter(i ->
            Objects.equals(i.getId(), id) && id != null)
            .findFirst().orElseThrow(() ->
                new OrderItemNotFoundException(this.id, id));
    }

    public void patchItem(Long id, String product, Integer quantity) {
        editable();
        var item = findItem(id);
        if (product != null) {
            if (items.stream().anyMatch(i -> i != item &&
                    i.getProduct().equals(product)))
                throw new OrderRuleException("Product already exists");
            if (!item.getProduct().equals(product)) {
                item.changeProduct(product);
                changed();
            }
        }
        if (quantity != null && quantity != item.getQuantity()) {
            item.changeQuantity(quantity);
            changed();
        }
    }

    public void removeItem(Long id) { removeItem(findItem(id)); }

    public void removeItem(OrderItemEntity item) {
        editable();
        if (!items.contains(item)) return;
        if (items.size() == 1)
            throw new OrderRuleException("Order must contain an item");
        items.remove(item);
        item.setOrder(null);
        changed();
    }

    public void replaceItems(List<OrderItemEntity> incoming) {
        editable();
        // Normalize and validate before touching the managed collection.
        if (incoming == null || incoming.isEmpty())
            throw new OrderRuleException("Order must contain an item");
        Map<String, Integer> desired = new LinkedHashMap<>();
        for (var item : incoming) {
            if (item.getOrder() != null)
                throw new OrderRuleException("Incoming item is attached");
            try {
                desired.merge(item.getProduct(), item.getQuantity(),
                    Math::addExact);
            } catch (ArithmeticException ex) {
                throw new OrderRuleException("Quantity overflow");
            }
        }
        for (var it = items.iterator(); it.hasNext();) {
            var item = it.next();
            Integer quantity = desired.remove(item.getProduct());
            if (quantity == null) {
                it.remove();
                item.setOrder(null);
                changed();
            } else if (quantity != item.getQuantity()) {
                item.changeQuantity(quantity);
                changed();
            }
        }
        desired.forEach((product, quantity) ->
            addItem(new OrderItemEntity(product, quantity)));
    }

    public void confirm() {
        transition(OrderStatus.CONFIRMED, OrderStatus.CREATED);
    }
    public void initiatePayment() {
        transition(OrderStatus.PAYMENT_PENDING, OrderStatus.CONFIRMED);
    }
    public void markAsPaid() {
        transition(OrderStatus.PAID, OrderStatus.PAYMENT_PENDING);
    }
    public void ship() {
        transition(OrderStatus.SHIPPED, OrderStatus.PAID);
    }
    public void cancel() {
        transition(OrderStatus.CANCELLED,
            OrderStatus.CREATED, OrderStatus.CONFIRMED);
    }
    private void transition(OrderStatus next, OrderStatus... allowed) {
        if (!Arrays.asList(allowed).contains(status))
            throw new OrderRuleException("Cannot transition from " +
                status + " to " + next);
        status = next;
    }
}
