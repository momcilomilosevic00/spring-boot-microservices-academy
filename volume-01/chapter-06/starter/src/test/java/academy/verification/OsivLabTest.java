package academy.verification;

import com.academy.order.OrderServiceApplication;
import com.academy.order.entity.*;
import com.academy.order.repository.OrderRepository;
import java.net.URI;
import java.net.http.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.web.bind.annotation.*;
import static org.junit.jupiter.api.Assertions.*;

class OsivLabTest {
    @RestController
    static class Fixture {
        private final OrderRepository repository;
        Fixture(OrderRepository repository) { this.repository = repository; }
        @GetMapping("/test/lazy/{id}")
        int size(@PathVariable Long id) {
            var order = repository.findById(id).orElseThrow();
            return order.getItems().size(); // deliberately outside service tx
        }
    }

    @Test
    void osivChangesLazyAccessOutsideServiceTransaction() throws Exception {
        for (boolean osiv : List.of(false, true)) {
            try (var context = new SpringApplicationBuilder(
                    OrderServiceApplication.class, Fixture.class)
                    .run("--server.port=0", "--spring.jpa.open-in-view=" + osiv);
                 var client = HttpClient.newHttpClient()) {
                var order = context.getBean(OrderRepository.class).save(
                    new OrderEntity(List.of(new OrderItemEntity("Laptop", 2))));
                int port = ((WebServerApplicationContext) context)
                    .getWebServer().getPort();
                var response = client.send(HttpRequest.newBuilder(URI.create(
                    "http://localhost:" + port + "/test/lazy/" + order.getId()))
                    .GET().build(), HttpResponse.BodyHandlers.ofString());
                assertEquals(osiv ? 200 : 500, response.statusCode());
                if (osiv) assertEquals("1", response.body());
                System.out.println("LAB osiv=" + osiv + " HTTP=" + response.statusCode());
            }
        }
    }
}
