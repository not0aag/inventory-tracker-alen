package com.example.inventory.model;

/** Raised when input fails domain validation. */
public class ValidationException extends DomainException {

    public ValidationException(String message) {
        super(message);
    }
}
