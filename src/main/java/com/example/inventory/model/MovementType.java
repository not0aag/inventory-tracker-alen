package com.example.inventory.model;

/** Types of stock movements recorded in the audit trail. */
public enum MovementType {
    RECEIVE,
    ISSUE,
    ADJUST,
    TRANSFER,
    RETURN
}
