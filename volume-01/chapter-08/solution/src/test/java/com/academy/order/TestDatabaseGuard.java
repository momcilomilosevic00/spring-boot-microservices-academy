package com.academy.order;

import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;

/** Pure test policy; no Spring context and no database mutation. */
final class TestDatabaseGuard {
    private TestDatabaseGuard() {}

    static final String IMAGE = "postgres:17.12";
    static final String REGULAR_DB = "academy_test";
    static final String RESTART_DB = "academy_restart";

    record Target(String url, String user, String password, String database,
                  String token) {
        // Never include the password or token in logs or exceptions.
        @Override public String toString() { return "Guarded PostgreSQL fixture"; }
    }

    record Identity(String database, String user, String sessionUser,
                    String token) {}

    static void rejectLegacyOverrides(Function<String, String> property) {
        for (String name : new String[]{
                "DB_URL", "DB_USER", "DB_PASSWORD", "TEST_DB_URL", "TEST_DB_USER",
                "TEST_DB_PASSWORD", "TEST_DB_DISPOSABLE",
                "spring.datasource.jndi-name", "spring.datasource.type",
                "spring.datasource.hikari.jdbc-url",
                "spring.datasource.hikari.data-source-class-name",
                "spring.datasource.hikari.data-source-jndi",
                "spring.liquibase.url", "spring.liquibase.user",
                "spring.liquibase.password", "spring.liquibase.driver-class-name"}) {
            if (property.apply(name) != null) {
                throw new IllegalStateException("Unsafe DB override present: " + name
                    + "; clear it before running tests");
            }
        }
        requireDefault(property, "spring.datasource.url",
                       "jdbc:postgresql://localhost:5432/orders");
        requireDefault(property, "spring.datasource.username", "orders");
        requireDefault(property, "spring.datasource.password", "orders");
        requireDefault(property, "spring.jpa.hibernate.ddl-auto", "validate");
        requireDefault(property, "spring.liquibase.change-log",
                       "classpath:db/changelog/db.changelog-master.xml");
        requireDefault(property, "spring.liquibase.enabled", "true");
        requireDefault(property, "spring.sql.init.mode", "never");
    }

    private static void requireDefault(Function<String, String> property,
                                       String key, String allowed) {
        String actual = property.apply(key);
        if (actual != null && !allowed.equals(actual)) {
            throw new IllegalStateException("Unsafe DB override present: " + key);
        }
    }

    static void requireUuid(String value, String description) {
        if (value == null || !value.matches(
                "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")) {
            throw new IllegalStateException("Missing/invalid " + description);
        }
        UUID.fromString(value);
    }

    static void requireContainerId(String id) {
        if (id == null || !id.matches("[0-9a-f]{64}")) {
            throw new IllegalStateException("Missing/invalid disposable container ID");
        }
    }

    /**
     * Inspect evidence: full ID, image, lease label, running, one port binding,
     * loopback address, assigned port, one mount and its type, destination,
     * anonymous volume name and no host binds. The token is also checked in SQL.
     */
    static Target restartTarget(String id, String token, String password,
                                String inspected) {
        requireContainerId(id);
        requireUuid(token, "restart lease");
        if (password == null || !password.matches("[0-9a-f]{64}")) {
            throw new IllegalStateException("Missing/invalid generated restart password");
        }
        String[] p = inspected.strip().split("\\|", -1);
        if (p.length != 14 || !id.equals(p[0]) || !IMAGE.equals(p[1])
                || !token.equals(p[2]) || !"true".equals(p[3])
                || !"1".equals(p[4]) || !"127.0.0.1".equals(p[5])
                || !p[6].matches("[0-9]{1,5}") || !"1".equals(p[7])
                || !"volume".equals(p[8])
                || !"/var/lib/postgresql/data".equals(p[9])
                || !p[10].matches("[0-9a-f]{64}") || !"0".equals(p[11]) || !"0".equals(p[12]) || !"0".equals(p[13])) {
            throw new IllegalStateException("Docker restart fixture is not isolated");
        }
        int port = Integer.parseInt(p[6]);
        if (port < 1 || port > 65535 || port == 5432) {
            throw new IllegalStateException("Unsafe restart port; use assigned loopback port");
        }
        return new Target("jdbc:postgresql://127.0.0.1:" + port + "/" + RESTART_DB,
                          RESTART_DB, password, RESTART_DB, token);
    }

    static void assertIdentity(Target expected, Identity actual) {
        requireUuid(expected.token(), "fixture lease");
        if (!(REGULAR_DB.equals(expected.database()) || RESTART_DB.equals(expected.database()))
                || !Objects.equals(expected.database(), actual.database())
                || !Objects.equals(expected.user(), actual.user())
                || !Objects.equals(expected.user(), actual.sessionUser())
                || !Objects.equals(expected.token(), actual.token())) {
            throw new IllegalStateException("PostgreSQL identity/lease mismatch; refusing writes");
        }
    }

    /** First connection is a read-only identity check, not a migration. */
    static void verifyIdentity(Target target) {
        var properties = new java.util.Properties();
        properties.setProperty("user", target.user());
        properties.setProperty("password", target.password());
        properties.setProperty("connectTimeout", "5");
        properties.setProperty("socketTimeout", "5");
        try (var connection = DriverManager.getConnection(target.url(), properties)) {
            connection.setReadOnly(true);
            try (var statement = connection.createStatement()) {
                statement.setQueryTimeout(5);
                try (var rows = statement.executeQuery(
                        "select current_database(), current_user, session_user, "
                        + "current_setting('academy.test_token', true)")) {
                    if (!rows.next()) throw new IllegalStateException("No fixture identity");
                    assertIdentity(target, new Identity(rows.getString(1), rows.getString(2),
                                                        rows.getString(3), rows.getString(4)));
                }
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to verify isolated PostgreSQL fixture "
                + "(SQLSTATE " + ex.getSQLState() + "); refusing writes");
        }
    }
}
