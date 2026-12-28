package com.academy.order;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import javax.sql.DataSource;
import liquibase.integration.spring.SpringLiquibase;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.test.context.ContextConfiguration;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Test-only: no route to an arbitrary JDBC URL. Never inherit the app datasource. */
@ContextConfiguration(initializers = DatabaseTestSupport.RegularInitializer.class)
abstract class DatabaseTestSupport {
    private static PostgreSQLContainer container;
    private static TestDatabaseGuard.Target regular;

    static synchronized TestDatabaseGuard.Target regularTarget() {
        if (regular == null) {
            String token = UUID.randomUUID().toString();
            container = new PostgreSQLContainer(TestDatabaseGuard.IMAGE)
                .withDatabaseName(TestDatabaseGuard.REGULAR_DB)
                .withUsername(TestDatabaseGuard.REGULAR_DB)
                .withPassword(UUID.randomUUID().toString() + UUID.randomUUID())
                .withCommand("postgres", "-c", "academy.test_token=" + token)
                .withReuse(false);
            container.start();
            regular = new TestDatabaseGuard.Target(container.getJdbcUrl(),
                container.getUsername(), container.getPassword(),
                TestDatabaseGuard.REGULAR_DB, token);
        }
        return regular;
    }

    public static final class RegularInitializer
            implements ApplicationContextInitializer<ConfigurableApplicationContext> {
        @Override public void initialize(ConfigurableApplicationContext context) {
            install(context, DatabaseTestSupport::regularTarget);
        }
    }

    public static final class RestartInitializer
            implements ApplicationContextInitializer<ConfigurableApplicationContext> {
        @Override public void initialize(ConfigurableApplicationContext context) {
            install(context, DatabaseTestSupport::restartTarget);
        }
    }

    static void install(ConfigurableApplicationContext context,
                        Supplier<TestDatabaseGuard.Target> select) {
        var env = context.getEnvironment();
        // Before a container, pool, migration or context bean is created.
        TestDatabaseGuard.rejectLegacyOverrides(env::getProperty);
        var vendor = Binder.get(env).bind("spring.jpa.properties",
                Bindable.mapOf(String.class, String.class)).orElse(Map.of());
        if (vendor.keySet().stream().anyMatch(k -> !k.equals("hibernate.generate_statistics"))) {
            throw new IllegalStateException("Unexpected JPA provider property in DB test");
        }
        var target = select.get();
        TestDatabaseGuard.verifyIdentity(target);
        if (!(context instanceof GenericApplicationContext generic)) {
            throw new IllegalStateException("Unsupported test context; refusing DB access");
        }
        // Override app defaults for diagnostics and prohibit script/schema generation.
        env.getPropertySources().addFirst(new MapPropertySource("academyGuardedDb", Map.of(
            "spring.datasource.url", target.url(),
            "spring.datasource.username", target.user(),
            "spring.datasource.password", target.password(),
            "spring.jpa.hibernate.ddl-auto", "validate",
            "spring.sql.init.mode", "never")));
        // Explicit, unbound test beans: no Hikari/JNDI/Liquibase URL fallback.
        generic.registerBean("dataSource", HikariDataSource.class, () -> {
            var config = new HikariConfig();
            config.setJdbcUrl(target.url());
            config.setUsername(target.user());
            config.setPassword(target.password());
            config.setConnectionInitSql("SET lock_timeout = '3s'");
            return new HikariDataSource(config);
        }, bd -> bd.setDestroyMethodName("close"));
        generic.registerBean("liquibase", SpringLiquibase.class, () -> {
            var liquibase = new SpringLiquibase();
            liquibase.setDataSource(generic.getBean(DataSource.class));
            liquibase.setChangeLog("classpath:db/changelog/db.changelog-master.xml");
            liquibase.setShouldRun(true);
            return liquibase;
        });
    }

    private static TestDatabaseGuard.Target restartTarget() {
        String id = System.getenv("ACADEMY_RESTART_CONTAINER");
        String token = System.getenv("ACADEMY_RESTART_TOKEN");
        String password = System.getenv("ACADEMY_RESTART_PASSWORD");
        TestDatabaseGuard.requireContainerId(id);
        TestDatabaseGuard.requireUuid(token, "restart lease");
        // Docker-managed running container, not an externally supplied JDBC URL.
        String template = "{{.Id}}|{{.Config.Image}}|"
		+ "{{index .Config.Labels `academy.test.lease`}}|{{.State.Running}}|"
		+ "{{len (index .NetworkSettings.Ports `5432/tcp`)}}|"
		+ "{{(index (index .NetworkSettings.Ports `5432/tcp`) 0).HostIp}}|"
		+ "{{(index (index .NetworkSettings.Ports `5432/tcp`) 0).HostPort}}|"
		+ "{{len .Mounts}}|{{(index .Mounts 0).Type}}|"
		+ "{{(index .Mounts 0).Destination}}|{{(index .Mounts 0).Name}}|"
		+ "{{with index .HostConfig `Binds`}}{{len .}}{{else}}0{{end}}|"
		+ "{{with index .HostConfig `Mounts`}}{{len .}}{{else}}0{{end}}|"
		+ "{{with index .HostConfig `VolumesFrom`}}{{len .}}{{else}}0{{end}}";
        Process process = null;
        try {
            process = new ProcessBuilder("docker", "inspect", "--type", "container",
                        "--format", template, id).redirectErrorStream(true).start();
            if (!process.waitFor(10, TimeUnit.SECONDS)) {
				throw new IllegalStateException(
					"Docker inspect timed out");
			}

			if (process.exitValue() != 0) {
				String output = new String(
					process.getInputStream().readAllBytes(),
					StandardCharsets.UTF_8);

				throw new IllegalStateException(
					"Docker inspect failed, exit code: "
						+ process.exitValue() + ", output: " + output);
			}
            String result = new String(process.getInputStream().readAllBytes(),
                                       StandardCharsets.UTF_8);
            return TestDatabaseGuard.restartTarget(id, token, password, result);
        } catch (java.io.IOException ex) {
            throw new IllegalStateException("Docker CLI unavailable; refusing restart lab");
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Docker fixture check interrupted");
        } finally {
            if (process != null && process.isAlive()) process.destroyForcibly();
        }
    }
}
