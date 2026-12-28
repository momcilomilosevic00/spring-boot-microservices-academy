package com.academy.order;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.mock.env.MockEnvironment;
import static org.junit.jupiter.api.Assertions.*;

class TestDatabaseGuardTest {
    private static final String ID = "a".repeat(64);
    private static final String VOLUME = "b".repeat(64);
    private static final String PASSWORD = "c".repeat(64);
    private static final String TOKEN = "12345678-1234-1234-1234-123456789abc";
    private static String inspect() {
        return ID + "|postgres:17.12|" + TOKEN
            + "|true|1|127.0.0.1|49152|1|volume|/var/lib/postgresql/data|"
            + VOLUME + "|0|0|0";
    }

    @Test void defaultAppSettingsDoNotSelectDevelopmentDatabase() {
        var defaults = Map.of("spring.datasource.url", "jdbc:postgresql://localhost:5432/orders",
            "spring.datasource.username", "orders", "spring.datasource.password", "orders",
            "spring.jpa.hibernate.ddl-auto", "validate");
        assertDoesNotThrow(() -> TestDatabaseGuard.rejectLegacyOverrides(defaults::get));
    }

    @Test void legacyUrlMarkerAndDedicatedNameAreNotAuthorization() {
        for (String url : new String[]{"jdbc:postgresql://localhost:5432/orders",
                                       "jdbc:postgresql://localhost:5432/academy_ch08_test"}) {
            var properties = Map.of("TEST_DB_URL", url, "TEST_DB_DISPOSABLE", "yes");
            assertThrows(IllegalStateException.class,
                () -> TestDatabaseGuard.rejectLegacyOverrides(properties::get));
        }
        assertThrows(IllegalStateException.class,
            () -> TestDatabaseGuard.rejectLegacyOverrides(
                Map.of("DB_URL", "jdbc:postgresql://localhost:5432/orders")::get));
    }

    @Test void wrongUrlSeparateLiquibaseAndJpaOverrideFailBeforeRegistration() {
        for (var entry : Map.of("spring.datasource.url", "jdbc:postgresql://remote/orders",
                "spring.liquibase.url", "jdbc:postgresql://localhost:5432/orders",
                "spring.jpa.hibernate.ddl-auto", "create-drop",
                "spring.jpa.properties.hibernate.connection.url",
                "jdbc:postgresql://localhost:5432/orders").entrySet()) {
            try (var context = new GenericApplicationContext()) {
                context.setEnvironment(new MockEnvironment().withProperty(
                    entry.getKey(), entry.getValue()));
                var selected = new AtomicBoolean(false);
                assertThrows(IllegalStateException.class, () ->
                    DatabaseTestSupport.install(context, () -> {
                        selected.set(true);
                        throw new AssertionError("Fixture selection must not happen");
                    }));
                assertFalse(selected.get());
                assertFalse(context.containsBeanDefinition("dataSource"));
                assertFalse(context.containsBeanDefinition("liquibase"));
            }
        }
    }

    @Test void restartAcceptsOnlyVerifiedDockerMetadata() {
        var target = TestDatabaseGuard.restartTarget(ID, TOKEN, PASSWORD, inspect());
        assertEquals("jdbc:postgresql://127.0.0.1:49152/academy_restart", target.url());
        assertEquals("academy_restart", target.user());
        assertFalse(target.toString().contains(PASSWORD));
    }

    @Test void restartRejectsMissingLeaseUnsafePortImageMountAndHost() {
        for (String invalid : new String[]{
                inspect().replace(TOKEN, UUID.randomUUID().toString()),
                inspect().replace("49152", "5432"),
                inspect().replace("127.0.0.1", "0.0.0.0"),
                inspect().replace("postgres:17.12", "postgres:latest"),
                inspect().replace("|1|volume|", "|1|bind|"),
                inspect().replace("|0|0|0", "|0|1|0"),
                inspect().replace("|0|0|0", "|0|0|1"),
                inspect().replace("|true|", "|false|")}) {
            assertThrows(IllegalStateException.class,
                () -> TestDatabaseGuard.restartTarget(ID, TOKEN, PASSWORD, invalid));
        }
        assertThrows(IllegalStateException.class,
            () -> TestDatabaseGuard.restartTarget(ID, null, PASSWORD, inspect()));
    }

    @Test void sameDatabaseNameButWrongServerLeaseOrRoleIsRejected() {
        var target = TestDatabaseGuard.restartTarget(ID, TOKEN, PASSWORD, inspect());
        var good = new TestDatabaseGuard.Identity("academy_restart", "academy_restart",
                                                  "academy_restart", TOKEN);
        assertDoesNotThrow(() -> TestDatabaseGuard.assertIdentity(target, good));
        for (var wrong : new TestDatabaseGuard.Identity[]{
                new TestDatabaseGuard.Identity("academy_restart", "academy_restart",
                    "academy_restart", UUID.randomUUID().toString()),
                new TestDatabaseGuard.Identity("orders", "academy_restart", "academy_restart", TOKEN),
                new TestDatabaseGuard.Identity("academy_restart", "orders", "orders", TOKEN),
                new TestDatabaseGuard.Identity("academy_restart", "academy_restart", "orders", TOKEN)}) {
            assertThrows(IllegalStateException.class,
                () -> TestDatabaseGuard.assertIdentity(target, wrong));
        }
    }
}
