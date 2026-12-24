package com.example.inventory.alert;

import com.example.inventory.model.Alert;

/** Destination for newly raised inventory alerts. */
public interface AlertChannel {

    void publish(Alert alert);
}
