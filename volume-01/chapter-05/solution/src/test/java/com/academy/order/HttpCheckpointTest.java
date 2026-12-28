package com.academy.order;

import com.jayway.jsonpath.JsonPath;
import java.net.URI;
import java.net.http.*;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import static org.junit.jupiter.api.Assertions.*;

public class HttpCheckpointTest {
    private int port;

    @Test
    void routesReturnExpectedRepresentations() throws Exception {
        try (var context = new SpringApplicationBuilder(OrderServiceApplication.class)
                .run("--server.port=0")) {
            port = ((WebServerApplicationContext) context).getWebServer().getPort();
            var hello = get("/hello");
            assertEquals(200, hello.statusCode());
            assertEquals("Order Service is running!", hello.body());
            var sample = get("/sample");
            assertEquals(200, sample.statusCode());
            assertEquals("Laptop", (String) JsonPath.read(sample.body(), "$.items[0].product"));
            assertEquals(2, (Integer) JsonPath.read(sample.body(), "$.items[0].quantity"));
            var info = get("/info");
            assertEquals(200, info.statusCode());
            assertEquals("order-service", (String) JsonPath.read(info.body(), "$.serviceName"));
            assertEquals("1.0.0", (String) JsonPath.read(info.body(), "$.version"));
            assertEquals(100, (Integer) JsonPath.read(info.body(), "$.maxOrders"));
            assertEquals(400, get("/demo-id").statusCode());
        }
    }
    private HttpResponse<String> get(String path) throws Exception {
        try (var client = HttpClient.newHttpClient()) {
            return client.send(HttpRequest.newBuilder(
                URI.create("http://localhost:" + port + "/api/orders" + path)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        }
    }
}
