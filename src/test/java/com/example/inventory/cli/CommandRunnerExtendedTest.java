package com.example.inventory.cli;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.inventory.AppContext;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CommandRunnerExtendedTest {

    private AppContext app;
    private CommandRunner runner;
    private ByteArrayOutputStream out;

    @TempDir Path tempDir;

    @BeforeEach
    void setUp() {
        app = AppContext.inMemory();
        out = new ByteArrayOutputStream();
        runner =
                new CommandRunner(
                        app,
                        new PrintStream(out, true, StandardCharsets.UTF_8),
                        new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8),
                        false,
                        false);
        runner.run(new String[] {"seed"});
        out.reset();
    }

    @AfterEach
    void tearDown() {
        app.close();
    }

    @Test
    void catalogStockAlertsReportsAndImportExport() throws Exception {
        assertThat(runner.run(new String[] {"category", "list"})).isEqualTo(ExitCodes.OK);
        assertThat(runner.run(new String[] {"category", "add", "--name", "Seasonal"}))
                .isEqualTo(ExitCodes.OK);
        assertThat(runner.run(new String[] {"supplier", "list"})).isEqualTo(ExitCodes.OK);
        assertThat(
                        runner.run(
                                new String[] {
                                    "supplier",
                                    "add",
                                    "--name",
                                    "New Vendor",
                                    "--email",
                                    "a@vendor.example",
                                    "--lead-time",
                                    "4"
                                }))
                .isEqualTo(ExitCodes.OK);
        assertThat(runner.run(new String[] {"product", "show", "USB-C-2M"}))
                .isEqualTo(ExitCodes.OK);
        assertThat(
                        runner.run(
                                new String[] {
                                    "product", "edit", "USB-C-2M", "--name", "USB-C Cable 2 meter"
                                }))
                .isEqualTo(ExitCodes.OK);
        assertThat(runner.run(new String[] {"stock", "receive", "USB-C-2M", "--qty", "2"}))
                .isEqualTo(ExitCodes.OK);
        assertThat(runner.run(new String[] {"stock", "return", "USB-C-2M", "--qty", "1"}))
                .isEqualTo(ExitCodes.OK);
        assertThat(runner.run(new String[] {"stock", "adjust", "USB-C-2M", "--qty", "40"}))
                .isEqualTo(ExitCodes.OK);
        assertThat(
                        runner.run(
                                new String[] {
                                    "stock",
                                    "transfer",
                                    "USB-C-2M",
                                    "--qty",
                                    "2",
                                    "--from",
                                    "MAIN",
                                    "--to",
                                    "EAST"
                                }))
                .isEqualTo(ExitCodes.OK);
        assertThat(runner.run(new String[] {"stock", "history", "USB-C-2M"}))
                .isEqualTo(ExitCodes.OK);
        assertThat(runner.run(new String[] {"alerts", "list", "--refresh"}))
                .isEqualTo(ExitCodes.OK);
        if (!app.alerts().listActive().isEmpty()) {
            long id = app.alerts().listActive().get(0).getId();
            assertThat(
                            runner.run(
                                    new String[] {
                                        "alerts", "snooze", Long.toString(id), "--hours", "1"
                                    }))
                    .isEqualTo(ExitCodes.OK);
        }
        assertThat(runner.run(new String[] {"report", "turnover"})).isEqualTo(ExitCodes.OK);
        assertThat(runner.run(new String[] {"report", "forecast", "--format", "csv"}))
                .isEqualTo(ExitCodes.OK);
        assertThat(runner.run(new String[] {"report", "movements", "--sku", "USB-C-2M"}))
                .isEqualTo(ExitCodes.OK);
        Path csv = tempDir.resolve("products.csv");
        runner.run(new String[] {"export", "products", "--file", csv.toString()});
        runner.run(new String[] {"export", "suppliers", "--format", "json"});
        runner.run(new String[] {"export", "movements"});
        assertThat(
                        runner.run(
                                new String[] {
                                    "import", "products", "--file", csv.toString(), "--dry-run"
                                }))
                .isEqualTo(ExitCodes.OK);
        Path suppliers = tempDir.resolve("suppliers.csv");
        Files.writeString(suppliers, app.io().exportSuppliersCsv());
        assertThat(runner.run(new String[] {"import", "suppliers", "--file", suppliers.toString()}))
                .isEqualTo(ExitCodes.OK);
        assertThat(runner.run(new String[] {"product", "remove", "STAPLER"}))
                .isEqualTo(ExitCodes.OK);
        assertThat(StockPilotCli.stripGlobalFlags(new String[] {"--storage", "memory", "status"}))
                .containsExactly("status");
        assertThat(
                        CommandRunner.configFromArgs(
                                        new String[] {
                                            "--storage", "memory", "--no-color", "--demo"
                                        })
                                .getStorageBackend()
                                .name())
                .isEqualTo("MEMORY");
    }
}
