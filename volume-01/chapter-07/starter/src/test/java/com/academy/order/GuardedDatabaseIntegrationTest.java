package com.academy.order;

import java.util.UUID;
import javax.sql.DataSource;
import liquibase.integration.spring.SpringLiquibase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class GuardedDatabaseIntegrationTest extends DatabaseTestSupport {
    @Autowired DataSource dataSource;
    @Autowired SpringLiquibase liquibase;
    @Autowired JdbcTemplate jdbc;

    @Test void migratedOnlyTheGeneratedFixtureAndRejectsWrongLeaseWithoutWrites() {
        var target = regularTarget();
        assertSame(dataSource, liquibase.getDataSource());
        assertEquals("academy_test",
            jdbc.queryForObject("select current_database()", String.class));
        assertEquals(target.token(), jdbc.queryForObject(
            "select current_setting('academy.test_token', true)", String.class));
        assertEquals(3L, jdbc.queryForObject(
            "select count(*) from databasechangelog", Long.class));
        long before = jdbc.queryForObject("select count(*) from orders", Long.class);
        var wrong = new TestDatabaseGuard.Target(target.url(), target.user(),
            target.password(), target.database(), UUID.randomUUID().toString());
        assertThrows(IllegalStateException.class,
            () -> TestDatabaseGuard.verifyIdentity(wrong));
        assertEquals(before, jdbc.queryForObject("select count(*) from orders", Long.class));
    }
}
