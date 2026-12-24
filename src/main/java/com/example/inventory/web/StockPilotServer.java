package com.example.inventory.web;

import com.example.inventory.AppContext;
import com.example.inventory.io.ImportResult;
import com.example.inventory.model.DomainException;
import com.example.inventory.model.InsufficientStockException;
import com.example.inventory.model.NotFoundException;
import com.example.inventory.model.Product;
import com.example.inventory.model.ProductQuery;
import com.example.inventory.model.StockStatus;
import com.example.inventory.model.ValidationException;
import com.example.inventory.report.ValuationReport;
import com.example.inventory.util.JsonMapper;
import com.example.inventory.util.Money;
import com.fasterxml.jackson.databind.JsonNode;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executors;

/** Lightweight REST API and static dashboard served by the JDK HTTP server. */
public final class StockPilotServer {

    private final AppContext app;
    private final String host;
    private final int requestedPort;
    private HttpServer server;

    public StockPilotServer(AppContext app, String host, int port) {
        this.app = app;
        this.host = host;
        this.requestedPort = port;
    }

    public void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(host, requestedPort), 0);
        server.createContext("/api", this::handleApi);
        server.createContext("/", this::handleStatic);
        server.setExecutor(Executors.newCachedThreadPool());
        server.start();
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    public int port() {
        return server.getAddress().getPort();
    }

    private void handleApi(HttpExchange exchange) throws IOException {
        try {
            addCors(exchange);
            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                send(exchange, 204, "");
                return;
            }
            String path = exchange.getRequestURI().getPath();
            String method = exchange.getRequestMethod().toUpperCase(Locale.ROOT);
            if (path.equals("/api/health") && method.equals("GET")) {
                sendJson(
                        exchange,
                        200,
                        Map.of("status", "ok", "storage", app.store().backendName()));
                return;
            }
            if (path.equals("/api/dashboard") && method.equals("GET")) {
                sendJson(exchange, 200, dashboard());
                return;
            }
            if (path.equals("/api/products") && method.equals("GET")) {
                sendJson(exchange, 200, listProducts(exchange));
                return;
            }
            if (path.equals("/api/products") && method.equals("POST")) {
                Product created = app.inventory().addProduct(readProduct(exchange, new Product()));
                sendJson(exchange, 201, created);
                return;
            }
            if (path.startsWith("/api/products/")) {
                handleProduct(exchange, path, method);
                return;
            }
            if (path.equals("/api/categories") && method.equals("GET")) {
                sendJson(exchange, 200, app.catalog().listCategories());
                return;
            }
            if (path.equals("/api/categories") && method.equals("POST")) {
                JsonNode body = readJson(exchange);
                sendJson(
                        exchange,
                        201,
                        app.catalog().addCategory(text(body, "name"), text(body, "description")));
                return;
            }
            if (path.equals("/api/suppliers") && method.equals("GET")) {
                sendJson(exchange, 200, app.catalog().listSuppliers());
                return;
            }
            if (path.equals("/api/suppliers") && method.equals("POST")) {
                JsonNode body = readJson(exchange);
                sendJson(
                        exchange,
                        201,
                        app.catalog()
                                .addSupplier(
                                        text(body, "name"),
                                        text(body, "contactName"),
                                        text(body, "email"),
                                        text(body, "phone"),
                                        body.path("leadTimeDays").asInt(0)));
                return;
            }
            if (path.equals("/api/movements") && method.equals("GET")) {
                String sku = query(exchange, "sku");
                sendJson(
                        exchange,
                        200,
                        sku == null
                                ? app.inventory().allMovements()
                                : app.inventory().movementsFor(sku));
                return;
            }
            if (path.equals("/api/alerts") && method.equals("GET")) {
                boolean history = "true".equalsIgnoreCase(query(exchange, "history"));
                sendJson(
                        exchange,
                        200,
                        history ? app.alerts().history() : app.alerts().listActive());
                return;
            }
            if (path.equals("/api/alerts/reorder") && method.equals("GET")) {
                sendJson(exchange, 200, app.alerts().reorderSuggestions());
                return;
            }
            if (path.startsWith("/api/alerts/") && path.endsWith("/ack") && method.equals("POST")) {
                long id = Long.parseLong(path.split("/")[3]);
                sendJson(exchange, 200, app.alerts().acknowledge(id));
                return;
            }
            if (path.startsWith("/api/alerts/")
                    && path.endsWith("/snooze")
                    && method.equals("POST")) {
                long id = Long.parseLong(path.split("/")[3]);
                JsonNode body = readJson(exchange);
                int hours = body.path("hours").asInt(24);
                sendJson(exchange, 200, app.alerts().snooze(id, Duration.ofHours(hours)));
                return;
            }
            if (path.equals("/api/reports/valuation") && method.equals("GET")) {
                sendJson(exchange, 200, app.reports().valuation());
                return;
            }
            if (path.equals("/api/reports/turnover") && method.equals("GET")) {
                sendJson(exchange, 200, app.reports().turnover(null, null));
                return;
            }
            if (path.equals("/api/reports/abc") && method.equals("GET")) {
                sendJson(exchange, 200, app.reports().abc());
                return;
            }
            if (path.equals("/api/reports/forecast") && method.equals("GET")) {
                sendJson(exchange, 200, app.reports().forecast(30));
                return;
            }
            if (path.equals("/api/reports/movements") && method.equals("GET")) {
                sendJson(
                        exchange, 200, app.reports().movements(query(exchange, "sku"), null, null));
                return;
            }
            if (path.equals("/api/seed") && method.equals("POST")) {
                sendJson(exchange, 200, Map.of("seeded", app.seed().seedDemoData()));
                return;
            }
            if (path.equals("/api/import/products") && method.equals("POST")) {
                String body = readBody(exchange);
                boolean dryRun = "true".equalsIgnoreCase(query(exchange, "dryRun"));
                ImportResult result =
                        body.trim().startsWith("[") || body.trim().startsWith("{")
                                ? app.io().importProductsJson(body, dryRun)
                                : app.io().importProductsCsv(body, dryRun);
                sendJson(exchange, result.hasErrors() ? 400 : 200, result);
                return;
            }
            sendJson(exchange, 404, new ApiError("not_found", "No route for " + path, 404));
        } catch (InsufficientStockException ex) {
            sendJson(exchange, 409, new ApiError("insufficient_stock", ex.getMessage(), 409));
        } catch (NotFoundException ex) {
            sendJson(exchange, 404, new ApiError("not_found", ex.getMessage(), 404));
        } catch (ValidationException ex) {
            sendJson(exchange, 400, new ApiError("validation_error", ex.getMessage(), 400));
        } catch (DomainException ex) {
            sendJson(exchange, 400, new ApiError("domain_error", ex.getMessage(), 400));
        } catch (Exception ex) {
            sendJson(exchange, 500, new ApiError("internal_error", ex.getMessage(), 500));
        }
    }

    private void handleProduct(HttpExchange exchange, String path, String method)
            throws IOException {
        String[] parts = path.split("/");
        if (parts.length < 4) {
            sendJson(exchange, 404, new ApiError("not_found", "Missing product id", 404));
            return;
        }
        Product product = app.inventory().requireBySkuOrId(parts[3]);
        if (parts.length == 4 && method.equals("GET")) {
            sendJson(exchange, 200, product);
            return;
        }
        if (parts.length == 4 && method.equals("PUT")) {
            Product updated = readProduct(exchange, product.copy());
            updated.setId(product.getId());
            sendJson(exchange, 200, app.inventory().replaceProduct(updated));
            return;
        }
        if (parts.length == 4 && method.equals("DELETE")) {
            sendJson(exchange, 200, app.inventory().deactivate(product.getId()));
            return;
        }
        if (parts.length == 5 && parts[4].equals("stock") && method.equals("POST")) {
            JsonNode body = readJson(exchange);
            String action = text(body, "action").toLowerCase(Locale.ROOT);
            int qty = body.path("quantity").asInt();
            String location = text(body, "location");
            String reason = text(body, "reason");
            String reference = text(body, "reference");
            String actor = text(body, "actor");
            Product result =
                    switch (action) {
                        case "receive" ->
                                app.inventory()
                                        .receive(
                                                product.getSku(),
                                                qty,
                                                location,
                                                reason,
                                                reference,
                                                actor);
                        case "issue" ->
                                app.inventory()
                                        .issue(
                                                product.getSku(),
                                                qty,
                                                location,
                                                reason,
                                                reference,
                                                actor);
                        case "adjust" ->
                                app.inventory()
                                        .adjust(product.getSku(), qty, location, reason, actor);
                        case "return" ->
                                app.inventory()
                                        .returnStock(
                                                product.getSku(),
                                                qty,
                                                location,
                                                reason,
                                                reference,
                                                actor);
                        case "transfer" ->
                                app.inventory()
                                        .transfer(
                                                product.getSku(),
                                                qty,
                                                text(body, "from"),
                                                text(body, "to"),
                                                reason,
                                                actor);
                        default -> throw new ValidationException("Unknown stock action: " + action);
                    };
            sendJson(exchange, 200, result);
            return;
        }
        sendJson(exchange, 404, new ApiError("not_found", "No route for " + path, 404));
    }

    private Map<String, Object> dashboard() {
        ValuationReport valuation = app.reports().valuation();
        List<Product> products = app.inventory().search(new ProductQuery().setActive(true)).items();
        long low = products.stream().filter(Product::isLowStock).count();
        long out = products.stream().filter(Product::isOutOfStock).count();
        Map<String, Integer> byCategory = new LinkedHashMap<>();
        for (Product product : products) {
            String name =
                    product.getCategoryId() == null
                            ? "Uncategorized"
                            : app.store()
                                    .categories()
                                    .findById(product.getCategoryId())
                                    .map(c -> c.getName())
                                    .orElse("Uncategorized");
            byCategory.merge(name, product.getQuantityOnHand(), Integer::sum);
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("productCount", valuation.productCount());
        payload.put("totalUnits", valuation.totalUnits());
        payload.put("inventoryCost", valuation.inventoryCost());
        payload.put("retailValue", valuation.retailValue());
        payload.put("lowStockCount", low);
        payload.put("outOfStockCount", out);
        payload.put("activeAlerts", app.alerts().listActive().size());
        payload.put("stockByCategory", byCategory);
        payload.put("alerts", app.alerts().listActive());
        payload.put("reorderSuggestions", app.alerts().reorderSuggestions());
        return payload;
    }

    private Object listProducts(HttpExchange exchange) {
        ProductQuery query = new ProductQuery();
        query.setSearch(query(exchange, "search"));
        if (query(exchange, "status") != null) {
            query.setStatus(
                    StockStatus.valueOf(query(exchange, "status").toUpperCase(Locale.ROOT)));
        }
        if (query(exchange, "sort") != null) {
            query.setSortField(
                    ProductQuery.SortField.valueOf(
                            query(exchange, "sort").toUpperCase(Locale.ROOT)));
        }
        query.setAscending(!"false".equalsIgnoreCase(query(exchange, "ascending")));
        if (query(exchange, "offset") != null) {
            query.setOffset(Integer.parseInt(query(exchange, "offset")));
        }
        if (query(exchange, "limit") != null) {
            query.setLimit(Integer.parseInt(query(exchange, "limit")));
        }
        if (!"true".equalsIgnoreCase(query(exchange, "all"))) {
            query.setActive(true);
        }
        return app.inventory().search(query);
    }

    private Product readProduct(HttpExchange exchange, Product product) throws IOException {
        JsonNode body = readJson(exchange);
        if (body.hasNonNull("sku")) {
            product.setSku(body.get("sku").asText());
        }
        if (body.hasNonNull("name")) {
            product.setName(body.get("name").asText());
        }
        if (body.has("description")) {
            product.setDescription(body.get("description").asText(null));
        }
        if (body.has("categoryId") && !body.get("categoryId").isNull()) {
            product.setCategoryId(body.get("categoryId").asLong());
        }
        if (body.has("supplierId") && !body.get("supplierId").isNull()) {
            product.setSupplierId(body.get("supplierId").asLong());
        }
        if (body.has("unitPrice")) {
            product.setUnitPrice(new BigDecimal(body.get("unitPrice").asText()));
        }
        if (body.has("costPrice")) {
            product.setCostPrice(new BigDecimal(body.get("costPrice").asText()));
        }
        if (body.has("quantityOnHand")) {
            product.setQuantityOnHand(body.get("quantityOnHand").asInt());
        }
        if (body.has("reorderPoint")) {
            product.setReorderPoint(body.get("reorderPoint").asInt());
        }
        if (body.has("reorderQuantity")) {
            product.setReorderQuantity(body.get("reorderQuantity").asInt());
        }
        if (body.has("maxStock") && !body.get("maxStock").isNull()) {
            product.setMaxStock(body.get("maxStock").asInt());
        }
        if (body.hasNonNull("unitOfMeasure")) {
            product.setUnitOfMeasure(body.get("unitOfMeasure").asText());
        }
        if (body.has("barcode")) {
            product.setBarcode(body.get("barcode").asText(null));
        }
        if (body.hasNonNull("location")) {
            product.setLocation(body.get("location").asText());
        }
        product.setUnitPrice(Money.of(product.getUnitPrice()));
        product.setCostPrice(Money.of(product.getCostPrice()));
        return product;
    }

    private void handleStatic(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        if (path.equals("/")) {
            path = "/index.html";
        }
        String resource = "/web" + path;
        try (InputStream in = StockPilotServer.class.getResourceAsStream(resource)) {
            if (in == null) {
                send(exchange, 404, "Not found");
                return;
            }
            byte[] bytes = in.readAllBytes();
            exchange.getResponseHeaders().set("Content-Type", contentType(path));
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        }
    }

    private JsonNode readJson(HttpExchange exchange) throws IOException {
        String body = readBody(exchange);
        if (body.isBlank()) {
            return JsonMapper.mapper().createObjectNode();
        }
        return JsonMapper.mapper().readTree(body);
    }

    private String readBody(HttpExchange exchange) throws IOException {
        return new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    }

    private void sendJson(HttpExchange exchange, int status, Object body) throws IOException {
        byte[] bytes = JsonMapper.mapper().writeValueAsBytes(body);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        addCors(exchange);
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    private void send(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    private void addCors(HttpExchange exchange) {
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders()
                .set("Access-Control-Allow-Methods", "GET,POST,PUT,DELETE,OPTIONS");
        exchange.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type");
    }

    private static String query(HttpExchange exchange, String name) {
        String raw = exchange.getRequestURI().getQuery();
        if (raw == null) {
            return null;
        }
        for (String part : raw.split("&")) {
            String[] kv = part.split("=", 2);
            if (kv[0].equals(name)) {
                return kv.length == 2
                        ? java.net.URLDecoder.decode(kv[1], StandardCharsets.UTF_8)
                        : "";
            }
        }
        return null;
    }

    private static String text(JsonNode body, String field) {
        return body.has(field) && !body.get(field).isNull() ? body.get(field).asText() : null;
    }

    private static String contentType(String path) {
        if (path.endsWith(".css")) {
            return "text/css; charset=utf-8";
        }
        if (path.endsWith(".js")) {
            return "application/javascript; charset=utf-8";
        }
        if (path.endsWith(".svg")) {
            return "image/svg+xml";
        }
        return "text/html; charset=utf-8";
    }
}
