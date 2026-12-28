package academy.verification;
import com.academy.order.OrderServiceApplication;
import com.academy.order.config.AppProperties;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.env.SystemEnvironmentPropertySource;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

public class ConfigurationTest {
    private int value(Map<String,Object> env, String... args) {
        var environment = new StandardEnvironment();
        environment.getPropertySources().replace(
            StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME,
            new SystemEnvironmentPropertySource("systemEnvironment", env));
        try (var ctx = new SpringApplicationBuilder(OrderServiceApplication.class)
                .environment(environment).web(WebApplicationType.NONE)
                .run(args)) {
            return ctx.getBean(AppProperties.class).maxOrders();
        }
    }
    @Test void baseAndProfiles() {
        assertEquals(100, value(Map.of()));
        assertEquals(10, value(Map.of(), "--spring.profiles.active=dev"));
        assertEquals(1000, value(Map.of(), "--spring.profiles.active=prod"));
        assertEquals(1000, value(Map.of(), "--spring.profiles.active=dev,prod"));
        assertEquals(10, value(Map.of(), "--spring.profiles.active=prod,dev"));
    }
    @Test void canonicalEnvironmentVariableAndCli() {
        assertEquals(500, value(Map.of("APP_MAXORDERS", "500"), "--spring.profiles.active=dev"));
        assertEquals(500, value(Map.of("APP_MAX_ORDERS", "500"), "--spring.profiles.active=dev"));
        assertEquals(600, value(Map.of("APP_MAXORDERS", "500"), "--app.max-orders=600"));
    }
    @Test void invalidWinningValueFailsInsteadOfFallingBack() {
        assertThrows(Exception.class, () -> value(Map.of("APP_MAXORDERS", "500"), "--app.max-orders=0"));
        assertThrows(Exception.class, () -> value(Map.of(), "--app.max-orders=abc"));
        assertThrows(Exception.class, () -> value(Map.of(), "--app.service-name="));
    }
}
