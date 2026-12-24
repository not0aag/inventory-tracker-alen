package com.example.inventory.web;

public record ApiError(String error, String message, int status) {}
