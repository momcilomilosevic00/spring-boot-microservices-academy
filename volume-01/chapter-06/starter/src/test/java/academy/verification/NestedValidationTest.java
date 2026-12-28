package academy.verification;

import com.academy.order.OrderServiceApplication;
import com.jayway.jsonpath.JsonPath;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.net.URI;
import java.net.http.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.web.bind.annotation.*;
import static org.junit.jupiter.api.Assertions.*;

class NestedValidationTest {
    record Line(@NotBlank @Size(min = 2) String product,
                @Min(1) int quantity) {}
    record Basket(@NotEmpty List<@Valid Line> items) {}

    @RestController
    static class Fixture {
        @PostMapping("/test/basket")
        public String check(@Valid @RequestBody Basket basket) {
            return "ok";
        }
        @PostMapping("/test/keyed-basket")
        public String keyed(@NotBlank @RequestHeader("Key") String key,
                @Valid @RequestBody Basket basket) {
            return "ok";
        }
    }

    @Test
    void nestedFieldPathsAndMultipleMessagesSurviveBothValidationRoutes()
            throws Exception {
        try (var context = new SpringApplicationBuilder(
                OrderServiceApplication.class, Fixture.class)
                .run("--server.port=0");
             var client = HttpClient.newHttpClient()) {
            int port = ((WebServerApplicationContext) context)
                .getWebServer().getPort();
            for (String path : List.of("/test/basket", "/test/keyed-basket")) {
                var req = HttpRequest.newBuilder(URI.create(
                        "http://localhost:" + port + path))
                    .header("Content-Type", "application/json")
                    .header("Key", "")
                    .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"items\":[{\"product\":\"\",\"quantity\":0}]}"))
                    .build();
                var response = client.send(req, HttpResponse.BodyHandlers.ofString());
                assertEquals(400, response.statusCode(), response.body());
                List<?> product = JsonPath.read(response.body(),
                    "$.errors['items[0].product']");
                List<?> quantity = JsonPath.read(response.body(),
                    "$.errors['items[0].quantity']");
                assertEquals(2, product.size());
                assertEquals(1, quantity.size());
                if (path.endsWith("keyed-basket")) {
                    List<?> key = JsonPath.read(response.body(), "$.errors.key");
                    assertEquals(1, key.size());
                }
            }
        }
    }
}
