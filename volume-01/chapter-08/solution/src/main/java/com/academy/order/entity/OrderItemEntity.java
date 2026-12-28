package com.academy.order.entity;

import jakarta.persistence.*;
import com.academy.order.exception.OrderRuleException;

@Entity
@Table(name = "order_items", uniqueConstraints =
    @UniqueConstraint(name = "uq_items_order_product",
        columnNames = {"order_id", "product"}))
public class OrderItemEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE,
        generator = "order_item_seq")
    @SequenceGenerator(name = "order_item_seq",
        sequenceName = "order_item_sequence", allocationSize = 50)
    private Long id;

    @Column(nullable = false)
    private String product;

    @Column(nullable = false,
        check = @CheckConstraint(name = "chk_items_quantity",
            constraint = "quantity > 0"))
    private int quantity;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private OrderEntity order;

    protected OrderItemEntity() {}

    public OrderItemEntity(String product, int quantity) {
        changeProduct(product);
        changeQuantity(quantity);
    }

    void changeProduct(String product) {
        if (product == null || product.isBlank() || product.length() > 255
                || product.indexOf(0) >= 0
                || !java.nio.charset.StandardCharsets.UTF_8
                    .newEncoder().canEncode(product))
            throw new OrderRuleException("Invalid product (nonblank, max 255 UTF-16 units, valid text)");
        this.product = product;
    }

    void changeQuantity(int quantity) {
        if (quantity < 1)
            throw new OrderRuleException("Quantity must be positive");
        this.quantity = quantity;
    }

    void setOrder(OrderEntity order) { this.order = order; }

    public Long getId() { return id; }
    public String getProduct() { return product; }
    public int getQuantity() { return quantity; }
    public OrderEntity getOrder() { return order; }
}
