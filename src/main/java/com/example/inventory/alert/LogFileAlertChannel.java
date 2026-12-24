package com.example.inventory.alert;

import com.example.inventory.model.Alert;
import com.example.inventory.model.DomainException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

public final class LogFileAlertChannel implements AlertChannel {

    private final Path file;

    public LogFileAlertChannel(Path file) {
        this.file = file;
    }

    @Override
    public void publish(Alert alert) {
        String line =
                alert.getCreatedAt()
                        + " "
                        + alert.getSeverity()
                        + " "
                        + alert.getType()
                        + " "
                        + alert.getSku()
                        + " "
                        + alert.getMessage()
                        + System.lineSeparator();
        try {
            if (file.getParent() != null) {
                Files.createDirectories(file.getParent());
            }
            Files.writeString(
                    file,
                    line,
                    StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND);
        } catch (IOException ex) {
            throw new DomainException("Unable to write alert log " + file, ex);
        }
    }
}
