package com.example.inventory.cli;

import com.example.inventory.AppContext;
import com.example.inventory.config.AppConfig;

/** Application entry point. */
public final class StockPilotCli {

    private StockPilotCli() {}

    public static void main(String[] args) {
        int code = execute(args);
        if (code != ExitCodes.OK) {
            System.exit(code);
        }
    }

    public static int execute(String[] args) {
        AppConfig config = CommandRunner.configFromArgs(args);
        try (AppContext app = new AppContext(config)) {
            CommandRunner runner =
                    new CommandRunner(app, System.out, System.err, config.isColor(), true);
            return runner.run(stripGlobalFlags(args));
        }
    }

    static String[] stripGlobalFlags(String[] args) {
        java.util.List<String> kept = new java.util.ArrayList<>();
        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            if (arg.equals("--storage")
                    || arg.equals("--data-dir")
                    || arg.equals("--port")
                    || arg.startsWith("--storage=")
                    || arg.startsWith("--data-dir=")
                    || arg.startsWith("--port=")) {
                if (!arg.contains("=") && i + 1 < args.length) {
                    i++;
                }
                continue;
            }
            if (arg.equals("--no-color") || arg.equals("--demo")) {
                continue;
            }
            kept.add(arg);
        }
        return kept.toArray(String[]::new);
    }
}
