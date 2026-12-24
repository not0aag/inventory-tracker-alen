package com.example.inventory.alert;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.inventory.model.Alert;
import com.example.inventory.model.AlertSeverity;
import com.example.inventory.model.AlertType;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AlertChannelTest {

    @TempDir Path tempDir;

    @Test
    void consoleAndLogChannelsPublish() throws Exception {
        Alert alert = new Alert();
        alert.setType(AlertType.LOW_STOCK);
        alert.setSeverity(AlertSeverity.WARNING);
        alert.setSku("ABC-1");
        alert.setMessage("low");
        alert.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));

        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        new ConsoleAlertChannel(new PrintStream(buffer)).publish(alert);
        assertThat(buffer.toString()).contains("ABC-1");

        Path log = tempDir.resolve("alerts.log");
        new LogFileAlertChannel(log).publish(alert);
        assertThat(Files.readString(log)).contains("LOW_STOCK");

        new WebhookAlertChannel("http://127.0.0.1:1/unused").publish(alert);
    }
}
