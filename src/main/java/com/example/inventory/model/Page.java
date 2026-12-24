package com.example.inventory.model;

import java.util.List;

/** Simple page of results plus the unpaged total. */
public record Page<T>(List<T> items, int total, int offset, int limit) {

    public Page {
        items = List.copyOf(items);
    }
}
