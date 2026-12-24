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

class CommandRunnerTest {

    private AppContext app;
    private ByteArrayOutputStream out;
    private ByteArrayOutputStream err;
    private CommandRunner runner;

    @TempDir Path tempDir;

    @BeforeEach
    void setUp() {
        app = AppContext.inMemory();
        out = new ByteArrayOutputStream();
        err = new ByteArrayOutputStream();
        runner =
                new CommandRunner(
                        app,
                        new PrintStream(out, true, StandardCharsets.UTF_8),
                        new PrintStream(err, true, StandardCharsets.UTF_8),
                        false,
                        false);
    }

    @AfterEach
    void tearDown() {
        app.close();
    }

    @Test
    void helpAndUnknownCommandExitCodes() {
        assertThat(runner.run(new String[] {"help"})).isEqualTo(ExitCodes.OK);
        assertThat(out.toString()).contains("StockPilot");
        assertThat(runner.run(new String[] {"nope"})).isEqualTo(ExitCodes.USAGE);
    }

    @Test
    void productLifecycleAndStockCommands() {
        assertThat(
                        runner.run(
                                new String[] {
                                    "product",
                                    "add",
                                    "--sku",
                                    "CLI-1",
                                    "--name",
                                    "CLI Item",
                                    "--price",
                                    "8.00",
                                    "--cost",
                                    "3.00",
                                    "--qty",
                                    "6",
                                    "--reorder-point",
                                    "2",
                                    "--reorder-qty",
                                    "4"
                                }))
                .isEqualTo(ExitCodes.OK);
        assertThat(runner.run(new String[] {"product", "list"})).isEqualTo(ExitCodes.OK);
        assertThat(out.toString()).contains("CLI-1");
        assertThat(runner.run(new String[] {"stock", "issue", "CLI-1", "--qty", "2"}))
                .isEqualTo(ExitCodes.OK);
        assertThat(runner.run(new String[] {"stock", "issue", "CLI-1", "--qty", "50"}))
                .isEqualTo(ExitCodes.INSUFFICIENT_STOCK);
        assertThat(runner.run(new String[] {"product", "show", "MISSING"}))
                .isEqualTo(ExitCodes.NOT_FOUND);
        assertThat(runner.run(new String[] {"alerts", "check", "CLI-1", "--threshold", "10"}))
                .isEqualTo(ExitCodes.OK);
        assertThat(out.toString()).contains("Alert: Stock level is low!");
    }

    @Test
    void seedReportsAndExport() throws Exception {
        assertThat(runner.run(new String[] {"seed"})).isEqualTo(ExitCodes.OK);
        assertThat(runner.run(new String[] {"report", "valuation"})).isEqualTo(ExitCodes.OK);
        assertThat(runner.run(new String[] {"report", "abc", "--format", "json"}))
                .isEqualTo(ExitCodes.OK);
        assertThat(runner.run(new String[] {"alerts", "reorder"})).isEqualTo(ExitCodes.OK);
        Path file = tempDir.resolve("products.csv");
        assertThat(runner.run(new String[] {"export", "products", "--file", file.toString()}))
                .isEqualTo(ExitCodes.OK);
        assertThat(Files.readString(file)).contains("USB-C-2M");
        assertThat(runner.run(new String[] {"status"})).isEqualTo(ExitCodes.OK);
    }

    @Test
    void tokenizeKeepsQuotedArguments() {
        assertThat(CommandRunner.tokenize("product add --name \"USB Cable\""))
                .containsExactly("product", "add", "--name", "USB Cable");
    }
}
