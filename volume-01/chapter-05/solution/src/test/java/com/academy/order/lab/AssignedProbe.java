package com.academy.order.lab;
import jakarta.persistence.*;
import org.springframework.data.domain.Persistable;
@Entity
@Table(name = "lab_assigned")
public class AssignedProbe implements Persistable<String> {
    @Id private String id;
    @Transient private boolean isNew = true;
    protected AssignedProbe() {}
    public AssignedProbe(String id) { this.id = id; }
    @Override public String getId() { return id; }
    @Override public boolean isNew() { return isNew; }
    @PostLoad @PrePersist
    void markNotNew() { isNew = false; }
}
