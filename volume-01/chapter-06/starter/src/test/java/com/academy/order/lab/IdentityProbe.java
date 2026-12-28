package com.academy.order.lab;
import jakarta.persistence.*;
@Entity
@Table(name = "lab_identity")
public class IdentityProbe {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private int quantity;
    protected IdentityProbe() {}
    public IdentityProbe(int quantity) { this.quantity = quantity; }
    public Long getId() { return id; }
}
