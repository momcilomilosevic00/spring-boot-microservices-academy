package com.academy.order.lab;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.transaction.*;
import org.springframework.transaction.support.TransactionTemplate;
import com.academy.order.OrderServiceApplication;
import static org.junit.jupiter.api.Assertions.*;

class IndependentContextLabTest {
    @TempDir Path temp;

    @Test
    void sequenceAllocationAcrossRestart() {
        String url = "jdbc:h2:file:" + temp.resolve("sequence").toAbsolutePath();
        long last;
        try (var ctx = new SpringApplicationBuilder(OrderServiceApplication.class)
                .web(WebApplicationType.NONE)
                .run("--spring.datasource.url=" + url,
                    "--spring.jpa.hibernate.ddl-auto=create")) {
            var repo = ctx.getBean(ProbeRepository.class);
            repo.save(new Probe(2));
            last = repo.save(new Probe(3)).getId();
        }
        try (var ctx = new SpringApplicationBuilder(OrderServiceApplication.class)
                .web(WebApplicationType.NONE)
                .run("--spring.datasource.url=" + url,
                    "--spring.jpa.hibernate.ddl-auto=validate")) {
            var repo = ctx.getBean(ProbeRepository.class);
            assertEquals(2, repo.count());
            long next = repo.save(new Probe(4)).getId();
            assertTrue(next > last + 1, "expected unused allocation gap");
            System.out.println("LAB restart | last=" + last + "; next=" + next);
        }
    }

    @Test
    void requiresNewCannotBorrowSecondConnectionFromOneConnectionPool() {
        try (var ctx = new SpringApplicationBuilder(OrderServiceApplication.class)
                .web(WebApplicationType.NONE)
                .run("--spring.datasource.hikari.maximum-pool-size=1",
                    "--spring.datasource.hikari.connection-timeout=250")) {
            var repo = ctx.getBean(ProbeRepository.class);
            var manager = ctx.getBean(PlatformTransactionManager.class);
            var outer = new TransactionTemplate(manager);
            var inner = new TransactionTemplate(manager);
            inner.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
            assertThrows(CannotCreateTransactionException.class, () ->
                outer.executeWithoutResult(status -> {
                    repo.saveAndFlush(new Probe(1)); // holds the sole connection
                    inner.executeWithoutResult(s -> repo.save(new Probe(2)));
                }));
            assertEquals(0L, repo.count());
            System.out.println("LAB pool | inner timed out acquiring connection; outer rolled back");
        }
    }
}
