package com.academy.order.lab;
import org.springframework.transaction.annotation.*;
public class TransactionExercises {
    private final ProbeRepository repository;
    private final Inner inner;
    public TransactionExercises(ProbeRepository repository, Inner inner) {
        this.repository = repository;
        this.inner = inner;
    }
    @Transactional
    public void saveThenFail() {
        repository.save(new Probe(7));
        throw new IllegalStateException("after save");
    }
    public void repositorySaveThenFail() {
        repository.save(new Probe(8));
        throw new IllegalStateException("after repository commit");
    }
    public void selfInvocation() { saveThenFail(); }

    @Transactional
    public void catchRequired() {
        repository.save(new Probe(11));
        try { inner.required(); }
        catch (IllegalStateException ignored) {}
    }

    @Transactional
    public void outerFailsAfterNew() {
        repository.save(new Probe(12));
        inner.independent();
        throw new IllegalStateException("outer fails");
    }

    public static class Inner {
        private final ProbeRepository repository;
        public Inner(ProbeRepository repository) { this.repository = repository; }
        @Transactional
        public void required() {
            repository.save(new Probe(13));
            throw new IllegalStateException("inner fails");
        }
        @Transactional(propagation = Propagation.REQUIRES_NEW)
        public void independent() { repository.save(new Probe(14)); }
    }
}
