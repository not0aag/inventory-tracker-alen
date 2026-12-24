package com.example.inventory.cli;

public final class ExitCodes {

    public static final int OK = 0;
    public static final int ERROR = 1;
    public static final int USAGE = 2;
    public static final int NOT_FOUND = 3;
    public static final int VALIDATION = 4;
    public static final int INSUFFICIENT_STOCK = 5;

    private ExitCodes() {}
}
