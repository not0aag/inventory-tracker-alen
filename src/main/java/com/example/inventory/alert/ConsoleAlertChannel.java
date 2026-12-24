package com.example.inventory.alert;

import com.example.inventory.model.Alert;
import java.io.PrintStream;

public final class ConsoleAlertChannel implements AlertChannel {

    private final PrintStream out;

    public ConsoleAlertChannel(PrintStream out) {
        this.out = out;
    }

    @Override
    public void publish(Alert alert) {
        out.println(
                "["
                        + alert.getSeverity()
                        + "] "
                        + alert.getType()
                        + " "
                        + alert.getSku()
                        + ": "
                        + alert.getMessage());
    }
}
