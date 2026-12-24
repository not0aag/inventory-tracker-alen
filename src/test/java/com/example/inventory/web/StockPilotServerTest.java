package com.example.inventory.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.inventory.AppContext;
import com.example.inventory.model.Product;
import com.example.inventory.util.Money;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class StockPilotServerTest {

    private AppContext app;
    private StockPilotServer server;
    private HttpClient client;
    private String base;

    @BeforeEach
    void setUp() throws Exception {
        app = AppContext.inMemory();
        Product product = new Product();
        product.setSku("API-1");
        product.setName("API Item");
        product.setUnitPrice(Money.of("9.00"));
        product.setCostPrice(Money.of("4.00"));
        product.setQuantityOnHand(5);
        product.setReorderPoint(2);
        product.setReorderQuantity(4);
        app.inventory().addProduct(product);
        server = new StockPilotServer(app, "127.0.0.1", 0);
        server.start();
        client = HttpClient.newHttpClient();
        base = "http://127.0.0.1:" + server.port();
    }

    @AfterEach
    void tearDown() {
        server.stop();
        app.close();
    }

    @Test
    void healthProductsStockAndErrors() throws Exception {
        HttpResponse<String> health = get("/api/health");
        assertThat(health.statusCode()).isEqualTo(200);
        assertThat(health.body()).contains("ok");

        HttpResponse<String> products = get("/api/products");
        assertThat(products.statusCode()).isEqualTo(200);
        assertThat(products.body()).contains("API-1");

        HttpResponse<String> issue =
                post(
                        "/api/products/API-1/stock",
                        "{\"action\":\"issue\",\"quantity\":2,\"reason\":\"sale\"}");
        assertThat(issue.statusCode()).isEqualTo(200);
        assertThat(issue.body()).contains("\"quantityOnHand\" : 3");

        HttpResponse<String> tooMany =
                post(
                        "/api/products/API-1/stock",
                        "{\"action\":\"issue\",\"quantity\":50,\"reason\":\"sale\"}");
        assertThat(tooMany.statusCode()).isEqualTo(409);

        HttpResponse<String> missing = get("/api/products/NOPE");
        assertThat(missing.statusCode()).isEqualTo(404);

        HttpResponse<String> dashboard = get("/api/dashboard");
        assertThat(dashboard.statusCode()).isEqualTo(200);
        assertThat(dashboard.body()).contains("productCount");

        HttpResponse<String> home = get("/");
        assertThat(home.statusCode()).isEqualTo(200);
        assertThat(home.body()).contains("StockPilot");
    }

    @Test
    void createProductAndReports() throws Exception {
        HttpResponse<String> created =
                post(
                        "/api/products",
                        """
                        {"sku":"API-2","name":"Second","unitPrice":"4.00","costPrice":"1.50","quantityOnHand":8,"reorderPoint":2,"reorderQuantity":3}
                        """);
        assertThat(created.statusCode()).isEqualTo(201);
        assertThat(get("/api/reports/valuation").statusCode()).isEqualTo(200);
        assertThat(get("/api/reports/forecast").statusCode()).isEqualTo(200);
        assertThat(get("/api/alerts").statusCode()).isEqualTo(200);
        assertThat(get("/api/movements").statusCode()).isEqualTo(200);
        assertThat(get("/api/categories").statusCode()).isEqualTo(200);
        assertThat(get("/api/suppliers").statusCode()).isEqualTo(200);
        assertThat(get("/api/reports/turnover").statusCode()).isEqualTo(200);
        assertThat(get("/api/reports/abc").statusCode()).isEqualTo(200);
        assertThat(get("/api/alerts/reorder").statusCode()).isEqualTo(200);
        assertThat(get("/styles.css").statusCode()).isEqualTo(200);
        assertThat(get("/app.js").statusCode()).isEqualTo(200);

        HttpResponse<String> category =
                post("/api/categories", "{\"name\":\"Cables\",\"description\":\"Wires\"}");
        assertThat(category.statusCode()).isEqualTo(201);
        HttpResponse<String> supplier =
                post(
                        "/api/suppliers",
                        "{\"name\":\"Cable Co\",\"contactName\":\"Lee\",\"email\":\"lee@cable.example\",\"leadTimeDays\":3}");
        assertThat(supplier.statusCode()).isEqualTo(201);

        HttpResponse<String> updated =
                client.send(
                        HttpRequest.newBuilder(URI.create(base + "/api/products/API-2"))
                                .header("Content-Type", "application/json")
                                .PUT(
                                        HttpRequest.BodyPublishers.ofString(
                                                "{\"name\":\"Second revised\",\"unitPrice\":\"4.50\",\"costPrice\":\"1.50\",\"reorderPoint\":2,\"reorderQuantity\":3}"))
                                .build(),
                        HttpResponse.BodyHandlers.ofString());
        assertThat(updated.statusCode()).isEqualTo(200);

        HttpResponse<String> receive =
                post(
                        "/api/products/API-2/stock",
                        "{\"action\":\"receive\",\"quantity\":2,\"reason\":\"po\"}");
        assertThat(receive.statusCode()).isEqualTo(200);
        HttpResponse<String> adjust =
                post(
                        "/api/products/API-2/stock",
                        "{\"action\":\"adjust\",\"quantity\":9,\"reason\":\"count\"}");
        assertThat(adjust.statusCode()).isEqualTo(200);

        if (!app.alerts().listActive().isEmpty()) {
            long id = app.alerts().listActive().get(0).getId();
            assertThat(post("/api/alerts/" + id + "/ack", "{}").statusCode()).isEqualTo(200);
        }
        HttpResponse<String> deleted =
                client.send(
                        HttpRequest.newBuilder(URI.create(base + "/api/products/API-2"))
                                .DELETE()
                                .build(),
                        HttpResponse.BodyHandlers.ofString());
        assertThat(deleted.statusCode()).isEqualTo(200);
        assertThat(get("/api/unknown").statusCode()).isEqualTo(404);
    }

    private HttpResponse<String> get(String path) throws Exception {
        return client.send(
                HttpRequest.newBuilder(URI.create(base + path)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String path, String body) throws Exception {
        return client.send(
                HttpRequest.newBuilder(URI.create(base + path))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(body))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
    }
}
