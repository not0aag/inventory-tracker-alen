package com.example.inventory.cli;

import com.example.inventory.AppContext;
import com.example.inventory.config.AppConfig;
import com.example.inventory.io.ImportResult;
import com.example.inventory.model.Alert;
import com.example.inventory.model.Category;
import com.example.inventory.model.DomainException;
import com.example.inventory.model.InsufficientStockException;
import com.example.inventory.model.NotFoundException;
import com.example.inventory.model.Page;
import com.example.inventory.model.Product;
import com.example.inventory.model.ProductQuery;
import com.example.inventory.model.ReorderSuggestion;
import com.example.inventory.model.StockMovement;
import com.example.inventory.model.StockStatus;
import com.example.inventory.model.Supplier;
import com.example.inventory.model.ValidationException;
import com.example.inventory.report.AbcReport;
import com.example.inventory.report.ForecastReport;
import com.example.inventory.report.TurnoverReport;
import com.example.inventory.report.ValuationReport;
import com.example.inventory.util.JsonMapper;
import com.example.inventory.util.Money;
import com.example.inventory.web.StockPilotServer;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Executes CLI subcommands and the interactive menu. */
public final class CommandRunner {

    private final AppContext app;
    private final PrintStream out;
    private final PrintStream err;
    private final Ansi ansi;
    private final boolean interactiveConfirm;

    public CommandRunner(AppContext app, PrintStream out, PrintStream err, boolean color) {
        this(app, out, err, color, true);
    }

    public CommandRunner(
            AppContext app,
            PrintStream out,
            PrintStream err,
            boolean color,
            boolean interactiveConfirm) {
        this.app = app;
        this.out = out;
        this.err = err;
        this.ansi = new Ansi(color);
        this.interactiveConfirm = interactiveConfirm;
    }

    public int run(String[] args) {
        try {
            CliArgs parsed = CliArgs.parse(args);
            if (parsed.flag("help") || parsed.flag("h") || parsed.positionals().isEmpty()) {
                if (parsed.positionals().isEmpty() && !parsed.flag("help") && !parsed.flag("h")) {
                    return interactive();
                }
                printHelp();
                return ExitCodes.OK;
            }
            return dispatch(parsed);
        } catch (InsufficientStockException ex) {
            err.println(ansi.red("Error: " + ex.getMessage()));
            return ExitCodes.INSUFFICIENT_STOCK;
        } catch (NotFoundException ex) {
            err.println(ansi.red("Error: " + ex.getMessage()));
            return ExitCodes.NOT_FOUND;
        } catch (ValidationException ex) {
            err.println(ansi.red("Error: " + ex.getMessage()));
            return ExitCodes.VALIDATION;
        } catch (DomainException ex) {
            err.println(ansi.red("Error: " + ex.getMessage()));
            return ExitCodes.ERROR;
        } catch (Exception ex) {
            err.println(ansi.red("Unexpected error: " + ex.getMessage()));
            return ExitCodes.ERROR;
        }
    }

    public int dispatch(CliArgs args) throws Exception {
        String command = args.positional(0).toLowerCase(Locale.ROOT);
        return switch (command) {
            case "help" -> {
                printHelp();
                yield ExitCodes.OK;
            }
            case "product" -> product(args);
            case "category" -> category(args);
            case "supplier" -> supplier(args);
            case "stock" -> stock(args);
            case "alerts" -> alerts(args);
            case "report" -> report(args);
            case "import" -> importData(args);
            case "export" -> exportData(args);
            case "seed" -> seed();
            case "serve" -> serve(args);
            case "interactive" -> interactive();
            case "status" -> status();
            default -> {
                err.println("Unknown command: " + command);
                printHelp();
                yield ExitCodes.USAGE;
            }
        };
    }

    private int product(CliArgs args) {
        String action = requireAction(args, 1, "list");
        return switch (action) {
            case "add" -> {
                Product draft = productFromArgs(args, new Product());
                Product saved = app.inventory().addProduct(draft);
                out.println(
                        ansi.green(
                                "Created product " + saved.getSku() + " (#" + saved.getId() + ")"));
                yield ExitCodes.OK;
            }
            case "list" -> {
                ProductQuery query = new ProductQuery();
                query.setSearch(args.option("search"));
                query.setActive(args.flag("all") ? null : true);
                if (args.option("status") != null) {
                    query.setStatus(
                            StockStatus.valueOf(args.option("status").toUpperCase(Locale.ROOT)));
                }
                if (args.option("sort") != null) {
                    query.setSortField(
                            ProductQuery.SortField.valueOf(
                                    args.option("sort").toUpperCase(Locale.ROOT)));
                }
                query.setAscending(!args.flag("desc"));
                query.setOffset(args.intOption("offset", 0));
                query.setLimit(args.intOption("limit", Integer.MAX_VALUE));
                Page<Product> page = app.inventory().search(query);
                printProducts(page.items());
                out.println(ansi.dim(page.total() + " product(s)"));
                yield ExitCodes.OK;
            }
            case "show" -> {
                Product product = app.inventory().requireBySkuOrId(requireTarget(args));
                printProduct(product);
                yield ExitCodes.OK;
            }
            case "edit" -> {
                Product current = app.inventory().requireBySkuOrId(requireTarget(args));
                Product updated = productFromArgs(args, current.copy());
                updated.setId(current.getId());
                Product saved = app.inventory().replaceProduct(updated);
                out.println(ansi.green("Updated " + saved.getSku()));
                yield ExitCodes.OK;
            }
            case "remove", "deactivate" -> {
                Product product = app.inventory().requireBySkuOrId(requireTarget(args));
                if (!confirm("Deactivate " + product.getSku() + "?")) {
                    out.println("Cancelled");
                    yield ExitCodes.OK;
                }
                app.inventory().deactivate(product.getId());
                out.println(ansi.yellow("Deactivated " + product.getSku()));
                yield ExitCodes.OK;
            }
            default -> usage("product add|list|show|edit|remove");
        };
    }

    private int category(CliArgs args) {
        String action = requireAction(args, 1, "list");
        return switch (action) {
            case "add" -> {
                Category category =
                        app.catalog()
                                .addCategory(
                                        args.requireOption("name"), args.option("description"));
                out.println(ansi.green("Created category " + category.getName()));
                yield ExitCodes.OK;
            }
            case "list" -> {
                List<List<String>> rows = new ArrayList<>();
                for (Category category : app.catalog().listCategories()) {
                    rows.add(
                            List.of(
                                    Long.toString(category.getId()),
                                    category.getName(),
                                    category.getDescription() == null
                                            ? ""
                                            : category.getDescription()));
                }
                out.print(TableFormatter.render(List.of("ID", "Name", "Description"), rows));
                yield ExitCodes.OK;
            }
            case "remove" -> {
                long id = Long.parseLong(requireTarget(args));
                if (!confirm("Delete category " + id + "?")) {
                    out.println("Cancelled");
                    yield ExitCodes.OK;
                }
                app.catalog().deleteCategory(id);
                out.println("Deleted category " + id);
                yield ExitCodes.OK;
            }
            default -> usage("category add|list|remove");
        };
    }

    private int supplier(CliArgs args) {
        String action = requireAction(args, 1, "list");
        return switch (action) {
            case "add" -> {
                Supplier supplier =
                        app.catalog()
                                .addSupplier(
                                        args.requireOption("name"),
                                        args.option("contact"),
                                        args.option("email"),
                                        args.option("phone"),
                                        args.intOption("lead-time", 0));
                out.println(ansi.green("Created supplier " + supplier.getName()));
                yield ExitCodes.OK;
            }
            case "list" -> {
                List<List<String>> rows = new ArrayList<>();
                for (Supplier supplier : app.catalog().listSuppliers()) {
                    rows.add(
                            List.of(
                                    Long.toString(supplier.getId()),
                                    supplier.getName(),
                                    n(supplier.getContactName()),
                                    n(supplier.getEmail()),
                                    Integer.toString(supplier.getLeadTimeDays()),
                                    supplier.isActive() ? "yes" : "no"));
                }
                out.print(
                        TableFormatter.render(
                                List.of("ID", "Name", "Contact", "Email", "Lead days", "Active"),
                                rows));
                yield ExitCodes.OK;
            }
            case "deactivate" -> {
                app.catalog().deactivateSupplier(Long.parseLong(requireTarget(args)));
                out.println("Supplier deactivated");
                yield ExitCodes.OK;
            }
            default -> usage("supplier add|list|deactivate");
        };
    }

    private int stock(CliArgs args) {
        String action = requireAction(args, 1, null);
        String sku = requireTarget(args);
        String actor = args.option("actor", app.config().getActor());
        return switch (action) {
            case "receive" -> {
                Product product =
                        app.inventory()
                                .receive(
                                        sku,
                                        args.requireInt("qty"),
                                        args.option("location"),
                                        args.option("reason", "Receive"),
                                        args.option("ref"),
                                        actor);
                out.println(
                        ansi.green(
                                "Received. "
                                        + product.getSku()
                                        + " now "
                                        + product.getQuantityOnHand()));
                yield ExitCodes.OK;
            }
            case "issue" -> {
                Product product =
                        app.inventory()
                                .issue(
                                        sku,
                                        args.requireInt("qty"),
                                        args.option("location"),
                                        args.option("reason", "Issue"),
                                        args.option("ref"),
                                        actor);
                out.println(
                        ansi.green(
                                "Issued. "
                                        + product.getSku()
                                        + " now "
                                        + product.getQuantityOnHand()));
                yield ExitCodes.OK;
            }
            case "adjust" -> {
                Product product =
                        app.inventory()
                                .adjust(
                                        sku,
                                        args.requireInt("qty"),
                                        args.option("location"),
                                        args.option("reason", "Adjust"),
                                        actor);
                out.println("Adjusted " + product.getSku() + " to " + product.getQuantityOnHand());
                yield ExitCodes.OK;
            }
            case "transfer" -> {
                Product product =
                        app.inventory()
                                .transfer(
                                        sku,
                                        args.requireInt("qty"),
                                        args.requireOption("from"),
                                        args.requireOption("to"),
                                        args.option("reason", "Transfer"),
                                        actor);
                out.println(
                        "Transferred "
                                + product.getSku()
                                + "; on hand "
                                + product.getQuantityOnHand());
                yield ExitCodes.OK;
            }
            case "return" -> {
                Product product =
                        app.inventory()
                                .returnStock(
                                        sku,
                                        args.requireInt("qty"),
                                        args.option("location"),
                                        args.option("reason", "Return"),
                                        args.option("ref"),
                                        actor);
                out.println(
                        "Returned stock. "
                                + product.getSku()
                                + " now "
                                + product.getQuantityOnHand());
                yield ExitCodes.OK;
            }
            case "history" -> {
                printMovements(app.inventory().movementsFor(sku));
                yield ExitCodes.OK;
            }
            default -> usage("stock receive|issue|adjust|transfer|return|history <sku>");
        };
    }

    private int alerts(CliArgs args) {
        String action = requireAction(args, 1, "list");
        return switch (action) {
            case "list" -> {
                if (args.flag("refresh")) {
                    app.alerts().evaluateAll();
                }
                List<Alert> alerts =
                        args.flag("history") ? app.alerts().history() : app.alerts().listActive();
                printAlerts(alerts);
                yield ExitCodes.OK;
            }
            case "ack" -> {
                app.alerts().acknowledge(Long.parseLong(requireTarget(args)));
                out.println("Alert acknowledged");
                yield ExitCodes.OK;
            }
            case "snooze" -> {
                int hours = args.intOption("hours", 24);
                app.alerts().snooze(Long.parseLong(requireTarget(args)), Duration.ofHours(hours));
                out.println("Alert snoozed for " + hours + " hour(s)");
                yield ExitCodes.OK;
            }
            case "reorder" -> {
                printReorder(app.alerts().reorderSuggestions());
                yield ExitCodes.OK;
            }
            case "check" -> {
                String sku = requireTarget(args);
                int threshold = args.intOption("threshold", 0);
                boolean ok = app.inventory().checkStockLevel(sku, threshold);
                String message = app.inventory().alertLowStock(sku, threshold);
                out.println("checkStockLevel(" + threshold + ") = " + ok);
                if (message != null) {
                    out.println(ansi.yellow(message));
                }
                yield ExitCodes.OK;
            }
            default -> usage("alerts list|ack|snooze|reorder|check");
        };
    }

    private int report(CliArgs args) throws Exception {
        String action = requireAction(args, 1, "valuation");
        String format = args.option("format", "table").toLowerCase(Locale.ROOT);
        Path output = args.option("out") == null ? null : Path.of(args.option("out"));
        Object payload;
        String table;
        switch (action) {
            case "valuation" -> {
                ValuationReport report = app.reports().valuation();
                payload = report;
                table = valuationTable(report);
            }
            case "turnover" -> {
                TurnoverReport report =
                        app.reports()
                                .turnover(
                                        parseInstant(args.option("from")),
                                        parseInstant(args.option("to")));
                payload = report;
                table = turnoverTable(report);
            }
            case "abc" -> {
                AbcReport report = app.reports().abc();
                payload = report;
                table = abcTable(report);
            }
            case "movements" -> {
                List<StockMovement> movements =
                        app.reports()
                                .movements(
                                        args.option("sku"),
                                        parseInstant(args.option("from")),
                                        parseInstant(args.option("to")));
                payload = movements;
                table = movementsTable(movements);
            }
            case "forecast" -> {
                ForecastReport report = app.reports().forecast(args.intOption("days", 30));
                payload = report;
                table = forecastTable(report);
            }
            default -> {
                return usage("report valuation|turnover|abc|movements|forecast");
            }
        }
        String rendered =
                switch (format) {
                    case "json" -> JsonMapper.mapper().writeValueAsString(payload);
                    case "csv" -> csvReport(action, payload);
                    default -> table;
                };
        if (output != null) {
            Files.writeString(output, rendered, StandardCharsets.UTF_8);
            out.println("Wrote " + output);
        } else {
            out.print(rendered.endsWith("\n") ? rendered : rendered + "\n");
        }
        return ExitCodes.OK;
    }

    private int importData(CliArgs args) throws IOException {
        String entity = requireAction(args, 1, "products");
        Path file = Path.of(args.requireOption("file"));
        String content = Files.readString(file, StandardCharsets.UTF_8);
        boolean json =
                file.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".json")
                        || "json".equalsIgnoreCase(args.option("format"));
        boolean dryRun = args.flag("dry-run");
        ImportResult result =
                switch (entity) {
                    case "products" ->
                            json
                                    ? app.io().importProductsJson(content, dryRun)
                                    : app.io().importProductsCsv(content, dryRun);
                    case "suppliers" ->
                            json
                                    ? app.io().importSuppliersJson(content, dryRun)
                                    : app.io().importSuppliersCsv(content, dryRun);
                    case "movements" -> app.io().importMovementsCsv(content, dryRun);
                    default -> throw new ValidationException("Unknown import entity: " + entity);
                };
        out.println(
                (dryRun ? "Dry-run: " : "")
                        + "created="
                        + result.created()
                        + " updated="
                        + result.updated()
                        + " errors="
                        + result.errors().size());
        for (ImportResult.RowError error : result.errors()) {
            err.println("Row " + error.rowNumber() + ": " + error.reason());
        }
        return result.hasErrors() ? ExitCodes.VALIDATION : ExitCodes.OK;
    }

    private int exportData(CliArgs args) throws IOException {
        String entity = requireAction(args, 1, "products");
        String format = args.option("format", "csv").toLowerCase(Locale.ROOT);
        String content =
                switch (entity) {
                    case "products" ->
                            "json".equals(format)
                                    ? app.io().exportProductsJson()
                                    : app.io().exportProductsCsv();
                    case "suppliers" ->
                            "json".equals(format)
                                    ? app.io().exportSuppliersJson()
                                    : app.io().exportSuppliersCsv();
                    case "movements" ->
                            "json".equals(format)
                                    ? app.io().exportMovementsJson()
                                    : app.io().exportMovementsCsv();
                    case "categories" -> app.io().exportCategoriesJson();
                    default -> throw new ValidationException("Unknown export entity: " + entity);
                };
        if (args.option("file") != null) {
            Files.writeString(Path.of(args.option("file")), content, StandardCharsets.UTF_8);
            out.println("Wrote " + args.option("file"));
        } else {
            out.print(content);
        }
        return ExitCodes.OK;
    }

    private int seed() {
        int count = app.seed().seedDemoData();
        if (count == 0) {
            out.println("Catalog already has products; seed skipped");
        } else {
            out.println(ansi.green("Seeded " + count + " demo products"));
        }
        return ExitCodes.OK;
    }

    private int serve(CliArgs args) throws IOException {
        int port = args.intOption("port", app.config().getServerPort());
        String host = args.option("host", app.config().getServerHost());
        StockPilotServer server = new StockPilotServer(app, host, port);
        server.start();
        out.println(ansi.cyan("StockPilot dashboard: http://" + host + ":" + server.port() + "/"));
        out.println("Press Ctrl+C to stop.");
        Runtime.getRuntime().addShutdownHook(new Thread(server::stop));
        try {
            Thread.currentThread().join();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
        return ExitCodes.OK;
    }

    private int status() {
        ValuationReport valuation = app.reports().valuation();
        out.println(ansi.bold("StockPilot"));
        out.println("Storage: " + app.store().backendName());
        out.println("Products: " + valuation.productCount());
        out.println("Units: " + valuation.totalUnits());
        out.println("Inventory cost: " + valuation.inventoryCost());
        out.println("Active alerts: " + app.alerts().listActive().size());
        return ExitCodes.OK;
    }

    private int interactive() throws IOException {
        out.println(ansi.bold("StockPilot interactive mode"));
        out.println("Type help for commands, exit to quit.");
        BufferedReader reader =
                new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        while (true) {
            out.print(ansi.cyan("stockpilot> "));
            out.flush();
            String line = reader.readLine();
            if (line == null) {
                break;
            }
            line = line.trim();
            if (line.isEmpty()) {
                continue;
            }
            if (line.equalsIgnoreCase("exit") || line.equalsIgnoreCase("quit")) {
                break;
            }
            run(tokenize(line));
        }
        return ExitCodes.OK;
    }

    private void printHelp() {
        out.println(
                """
                StockPilot — inventory management

                Usage:
                  stockpilot [--storage sqlite|json|memory] [--data-dir DIR] [--no-color] <command>

                Commands:
                  product add|list|show|edit|remove
                  category add|list|remove
                  supplier add|list|deactivate
                  stock receive|issue|adjust|transfer|return|history <sku>
                  alerts [list|ack|snooze|reorder|check]
                  report valuation|turnover|abc|movements|forecast [--format table|csv|json]
                  import products|suppliers|movements --file PATH [--dry-run]
                  export products|suppliers|movements [--format csv|json] [--file PATH]
                  seed
                  serve [--port 8080]
                  status
                  interactive

                Global flags:
                  --storage, --data-dir, --no-color, --demo, --help
                """);
    }

    private void printProducts(List<Product> products) {
        List<List<String>> rows = new ArrayList<>();
        for (Product product : products) {
            String status = product.stockStatus().name();
            rows.add(
                    List.of(
                            product.getSku(),
                            product.getName(),
                            ansi.status(
                                    product.stockStatus(),
                                    Integer.toString(product.getQuantityOnHand())),
                            Integer.toString(product.getReorderPoint()),
                            product.getUnitPrice().toPlainString(),
                            product.getLocation(),
                            ansi.status(product.stockStatus(), status)));
        }
        out.print(
                TableFormatter.render(
                        List.of("SKU", "Name", "Qty", "ROP", "Price", "Loc", "Status"), rows));
    }

    private void printProduct(Product product) {
        out.println(ansi.bold(product.getSku() + "  " + product.getName()));
        out.println(
                "Qty: "
                        + ansi.status(
                                product.stockStatus(),
                                Integer.toString(product.getQuantityOnHand())));
        out.println("Price/Cost: " + product.getUnitPrice() + " / " + product.getCostPrice());
        out.println(
                "Reorder: point "
                        + product.getReorderPoint()
                        + ", qty "
                        + product.getReorderQuantity());
        out.println("Location: " + product.getLocation() + " " + product.getStockByLocation());
        out.println("Active: " + product.isActive());
        if (product.getDescription() != null) {
            out.println(product.getDescription());
        }
    }

    private void printAlerts(List<Alert> alerts) {
        List<List<String>> rows = new ArrayList<>();
        for (Alert alert : alerts) {
            rows.add(
                    List.of(
                            Long.toString(alert.getId()),
                            alert.getSeverity().name(),
                            alert.getType().name(),
                            alert.getSku(),
                            alert.getMessage(),
                            Integer.toString(alert.getSuggestedReorderQuantity())));
        }
        out.print(
                TableFormatter.render(
                        List.of("ID", "Severity", "Type", "SKU", "Message", "Reorder"), rows));
    }

    private void printReorder(List<ReorderSuggestion> suggestions) {
        List<List<String>> rows = new ArrayList<>();
        for (ReorderSuggestion suggestion : suggestions) {
            rows.add(
                    List.of(
                            suggestion.sku(),
                            suggestion.name(),
                            Integer.toString(suggestion.quantityOnHand()),
                            Integer.toString(suggestion.suggestedQuantity()),
                            Integer.toString(suggestion.leadTimeDays()),
                            suggestion.reason()));
        }
        out.print(
                TableFormatter.render(
                        List.of("SKU", "Name", "On hand", "Suggest", "Lead", "Reason"), rows));
    }

    private void printMovements(List<StockMovement> movements) {
        out.print(movementsTable(movements));
    }

    private String valuationTable(ValuationReport report) {
        List<List<String>> rows = new ArrayList<>();
        for (ValuationReport.ValuationLine line : report.lines()) {
            rows.add(
                    List.of(
                            line.sku(),
                            line.name(),
                            Integer.toString(line.quantity()),
                            line.costValue().toPlainString(),
                            line.retailValue().toPlainString(),
                            line.margin().toPlainString()));
        }
        return TableFormatter.render(
                        List.of("SKU", "Name", "Qty", "Cost value", "Retail", "Margin"), rows)
                + "Total cost "
                + report.inventoryCost()
                + "  retail "
                + report.retailValue()
                + "  margin "
                + report.potentialMargin()
                + "\n";
    }

    private String turnoverTable(TurnoverReport report) {
        return "COGS "
                + report.costOfGoodsIssued()
                + "  avg inventory "
                + report.averageInventoryCost()
                + "  turnover "
                + report.turnoverRatio()
                + "\nFast movers:\n"
                + moverTable(report.fastMovers())
                + "Slow movers:\n"
                + moverTable(report.slowMovers());
    }

    private String moverTable(List<TurnoverReport.MoverLine> lines) {
        List<List<String>> rows = new ArrayList<>();
        for (TurnoverReport.MoverLine line : lines) {
            rows.add(
                    List.of(
                            line.sku(),
                            line.name(),
                            Integer.toString(line.issuedQuantity()),
                            line.issuedValue().toPlainString()));
        }
        return TableFormatter.render(List.of("SKU", "Name", "Issued", "Value"), rows);
    }

    private String abcTable(AbcReport report) {
        List<List<String>> rows = new ArrayList<>();
        for (AbcReport.AbcLine line : report.lines()) {
            rows.add(
                    List.of(
                            line.classification(),
                            line.sku(),
                            line.name(),
                            line.annualValue().toPlainString(),
                            line.sharePercent().toPlainString(),
                            line.cumulativePercent().toPlainString()));
        }
        return TableFormatter.render(
                List.of("Class", "SKU", "Name", "Value", "Share %", "Cumul %"), rows);
    }

    private String movementsTable(List<StockMovement> movements) {
        List<List<String>> rows = new ArrayList<>();
        for (StockMovement movement : movements) {
            rows.add(
                    List.of(
                            Long.toString(movement.getId()),
                            movement.getTimestamp() == null
                                    ? ""
                                    : movement.getTimestamp().toString(),
                            movement.getSku(),
                            movement.getType().name(),
                            Integer.toString(movement.getQuantity()),
                            Integer.toString(movement.getQuantityAfter()),
                            n(movement.getReason())));
        }
        return TableFormatter.render(
                List.of("ID", "When", "SKU", "Type", "Qty", "After", "Reason"), rows);
    }

    private String forecastTable(ForecastReport report) {
        List<List<String>> rows = new ArrayList<>();
        for (ForecastReport.ForecastLine line : report.lines()) {
            rows.add(
                    List.of(
                            line.sku(),
                            line.name(),
                            Integer.toString(line.quantityOnHand()),
                            line.averageDailyUsage().toPlainString(),
                            line.daysOfStockRemaining() == null
                                    ? "n/a"
                                    : line.daysOfStockRemaining().toPlainString(),
                            Integer.toString(line.suggestedReorderPoint())));
        }
        return TableFormatter.render(
                List.of("SKU", "Name", "Qty", "Daily use", "Days left", "Suggested ROP"), rows);
    }

    private String csvReport(String action, Object payload) {
        if (payload instanceof ValuationReport report) {
            List<List<String>> rows = new ArrayList<>();
            for (ValuationReport.ValuationLine line : report.lines()) {
                rows.add(
                        List.of(
                                line.sku(),
                                Integer.toString(line.quantity()),
                                line.costValue().toPlainString(),
                                line.retailValue().toPlainString()));
            }
            return com.example.inventory.io.CsvSupport.write(
                    List.of("sku", "quantity", "costValue", "retailValue"), rows);
        }
        try {
            return JsonMapper.mapper().writeValueAsString(payload);
        } catch (Exception ex) {
            return String.valueOf(payload);
        }
    }

    private Product productFromArgs(CliArgs args, Product product) {
        if (args.option("sku") != null) {
            product.setSku(args.option("sku"));
        }
        if (args.option("name") != null) {
            product.setName(args.option("name"));
        }
        if (args.option("description") != null) {
            product.setDescription(args.option("description"));
        }
        if (args.option("price") != null) {
            product.setUnitPrice(Money.of(args.option("price")));
        }
        if (args.option("cost") != null) {
            product.setCostPrice(Money.of(args.option("cost")));
        }
        if (args.option("qty") != null) {
            product.setQuantityOnHand(args.intOption("qty", 0));
        }
        if (args.option("reorder-point") != null) {
            product.setReorderPoint(args.intOption("reorder-point", 0));
        }
        if (args.option("reorder-qty") != null) {
            product.setReorderQuantity(args.intOption("reorder-qty", 0));
        }
        if (args.option("max-stock") != null) {
            product.setMaxStock(args.intOption("max-stock", 0));
        }
        if (args.option("uom") != null) {
            product.setUnitOfMeasure(args.option("uom"));
        }
        if (args.option("barcode") != null) {
            product.setBarcode(args.option("barcode"));
        }
        if (args.option("location") != null) {
            product.setLocation(args.option("location"));
        }
        if (args.option("category") != null) {
            product.setCategoryId(resolveCategory(args.option("category")));
        }
        if (args.option("supplier") != null) {
            product.setSupplierId(resolveSupplier(args.option("supplier")));
        }
        return product;
    }

    private long resolveCategory(String value) {
        if (value.chars().allMatch(Character::isDigit)) {
            return app.catalog().requireCategory(Long.parseLong(value)).getId();
        }
        return app.catalog().requireCategoryByName(value).getId();
    }

    private long resolveSupplier(String value) {
        if (value.chars().allMatch(Character::isDigit)) {
            return app.catalog().requireSupplier(Long.parseLong(value)).getId();
        }
        return app.catalog().requireSupplierByName(value).getId();
    }

    private String requireAction(CliArgs args, int index, String fallback) {
        String action = args.positional(index);
        if (action == null) {
            if (fallback != null) {
                return fallback;
            }
            throw new ValidationException("Missing action");
        }
        return action.toLowerCase(Locale.ROOT);
    }

    private String requireTarget(CliArgs args) {
        String target = args.positional(2);
        if (target == null) {
            target = args.option("sku");
        }
        if (target == null) {
            throw new ValidationException("Missing SKU or id");
        }
        return target;
    }

    private int usage(String message) {
        err.println("Usage: " + message);
        return ExitCodes.USAGE;
    }

    private boolean confirm(String prompt) {
        if (!interactiveConfirm) {
            return true;
        }
        out.print(prompt + " [y/N] ");
        out.flush();
        try {
            BufferedReader reader =
                    new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
            String line = reader.readLine();
            return line != null && line.trim().equalsIgnoreCase("y");
        } catch (IOException ex) {
            return false;
        }
    }

    private Instant parseInstant(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return Instant.parse(value);
    }

    private static String n(String value) {
        return value == null ? "" : value;
    }

    static String[] tokenize(String line) {
        List<String> tokens = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                quoted = !quoted;
            } else if (Character.isWhitespace(c) && !quoted) {
                if (current.length() > 0) {
                    tokens.add(current.toString());
                    current.setLength(0);
                }
            } else {
                current.append(c);
            }
        }
        if (current.length() > 0) {
            tokens.add(current.toString());
        }
        return tokens.toArray(String[]::new);
    }

    public static AppConfig configFromArgs(String[] args) {
        AppConfig config = AppConfig.loadDefaults();
        CliArgs parsed = CliArgs.parse(args);
        if (parsed.option("storage") != null) {
            config.setStorageBackend(parsed.option("storage"));
        }
        if (parsed.option("data-dir") != null) {
            config.setDataDir(Path.of(parsed.option("data-dir")));
        }
        if (parsed.flag("no-color")) {
            config.setColor(false);
        }
        if (parsed.flag("demo")) {
            config.setSeedOnEmpty(true);
        }
        if (parsed.option("port") != null) {
            config.setServerPort(parsed.intOption("port", config.getServerPort()));
        }
        return config;
    }
}
