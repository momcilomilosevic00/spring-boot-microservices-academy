package com.academy.order;

import com.jayway.jsonpath.JsonPath;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import org.junit.jupiter.api.*;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import static org.junit.jupiter.api.Assertions.*;

class CrudHttpTest {
    private ConfigurableApplicationContext context;
    private HttpClient client;
    private String base;
    private int keySequence;

    @BeforeEach
    void start() {
        context = new SpringApplicationBuilder(OrderServiceApplication.class)
            .run("--server.port=0");
        int port = ((WebServerApplicationContext) context)
            .getWebServer().getPort();
        base = "http://localhost:" + port;
        client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5)).build();
    }

    @AfterEach
    void stop() {
        if (client != null) client.close();
        if (context != null) context.close();
    }

    private HttpResponse<String> send(String method, String path, String body)
            throws Exception {
        var builder = HttpRequest.newBuilder(URI.create(base + path))
            .timeout(Duration.ofSeconds(10));
        if (body != null) builder.header("Content-Type", "application/json");
        if (method.equals("POST")) {
            builder.header("Idempotency-Key", "CRUD-" + ++keySequence);
        }
        return client.send(builder.method(method, body == null
            ? HttpRequest.BodyPublishers.noBody()
            : HttpRequest.BodyPublishers.ofString(body)).build(),
            HttpResponse.BodyHandlers.ofString());
    }

    private String create() throws Exception {
        var response = send("POST", "/api/orders",
            """
            {"product":"Laptop","quantity":2}
            """);
        assertEquals(201, response.statusCode());
        var path = response.headers().firstValue("Location").orElseThrow();
        assertEquals("/api/orders/" + JsonPath.read(response.body(), "$.id"), path);
        assertEquals("CREATED", (String) JsonPath.read(response.body(), "$.status"));
        return path;
    }

    @Test
    void crudContract() throws Exception {
        var empty = send("GET", "/api/orders", null);
        assertEquals(200, empty.statusCode());
        assertEquals("[]", empty.body());
        String path = create();
        assertEquals(200, send("GET", path, null).statusCode());
        assertEquals(1, (Integer) JsonPath.read(
            send("GET", "/api/orders", null).body(), "$.length()"));
        String put = """
            {"product":"Monitor","quantity":3}
            """;
        for (int i = 0; i < 2; i++) {
            var response = send("PUT", path, put);
            assertEquals(200, response.statusCode());
            assertEquals("Monitor", (String) JsonPath.read(response.body(), "$.product"));
            assertEquals(3, (Integer) JsonPath.read(response.body(), "$.quantity"));
        }
        for (int i = 0; i < 2; i++) {
            var patch = send("PATCH", path, "{\"quantity\":5}");
            assertEquals(200, patch.statusCode());
            assertEquals("Monitor", (String) JsonPath.read(patch.body(), "$.product"));
            assertEquals(5, (Integer) JsonPath.read(patch.body(), "$.quantity"));
        }
        var renamed = send("PATCH", path, "{\"product\":\"Keyboard\"}");
        assertEquals(200, renamed.statusCode());
        assertEquals(5, (Integer) JsonPath.read(renamed.body(), "$.quantity"));
        var removed = send("DELETE", path, null);
        assertEquals(204, removed.statusCode());
        assertEquals("", removed.body());
        assertEquals(404, send("DELETE", path, null).statusCode());
        assertEquals(404, send("GET", path, null).statusCode());
        assertEquals("[]", send("GET", "/api/orders", null).body());
    }

    @Test
    void validationAndMissingResources() throws Exception {
        for (String body : new String[]{
            "{\"product\":\"\",\"quantity\":0}",
            "{\"product\":\"Laptop\"}",
            "{\"product\":",
            "{}"}) {
            assertEquals(400, send("POST", "/api/orders", body).statusCode());
        }
        assertEquals("[]", send("GET", "/api/orders", null).body());
        String path = create();
        assertEquals(400, send("PUT", path, "{\"quantity\":3}").statusCode());
        assertEquals(400, send("PATCH", path, "{\"quantity\":0}").statusCode());
        assertEquals(400, send("PATCH", path, "{\"product\":\"   \"}").statusCode());
        var ignoredNull = send("PATCH", path, "{\"product\":null,\"quantity\":null}");
        assertEquals(200, ignoredNull.statusCode());
        assertEquals("Laptop", (String) JsonPath.read(ignoredNull.body(), "$.product"));
        assertEquals(2, (Integer) JsonPath.read(ignoredNull.body(), "$.quantity"));
        assertEquals(404, send("PUT", "/api/orders/999", 
            "{\"product\":\"Laptop\",\"quantity\":2}").statusCode());
        assertEquals(404, send("PATCH", "/api/orders/999", 
            "{\"quantity\":2}").statusCode());
    }

    @Test
    void differentKeysCreateDistinctResources() throws Exception {
        assertNotEquals(create(), create());
        assertEquals(2, (Integer) JsonPath.read(
            send("GET", "/api/orders", null).body(), "$.length()"));
    }
}
