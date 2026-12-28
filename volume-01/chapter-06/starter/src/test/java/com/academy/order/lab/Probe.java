package com.academy.order.lab;
import jakarta.persistence.*;
@Entity
@Table(name = "lab_probe")
public class Probe {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE,
        generator = "probe_seq")
    @SequenceGenerator(name = "probe_seq", sequenceName = "lab_probe_seq",
        allocationSize = 50)
    private Long id;
    private int quantity;
    protected Probe() {}
    public Probe(int quantity) { this.quantity = quantity; }
    public Long getId() { return id; }
    public int getQuantity() { return quantity; }
    public void changeQuantity(int quantity) { this.quantity = quantity; }
}
