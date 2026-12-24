package com.example.inventory.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;

/** Runtime configuration loaded from defaults, an optional file, and CLI overrides. */
public final class AppConfig {

    public enum StorageBackend {
        SQLITE,
        JSON,
        MEMORY
    }

    private StorageBackend storageBackend = StorageBackend.SQLITE;
    private Path dataDir = Path.of("./data");
    private String sqliteFile = "stockpilot.db";
    private String jsonFile = "stockpilot.json";
    private boolean backordersEnabled;
    private String defaultLocation = "MAIN";
    private String actor = "system";
    private int deadStockDays = 90;
    private String webhookUrl = "";
    private Path alertLogFile = Path.of("./data/alerts.log");
    private int serverPort = 8080;
    private String serverHost = "127.0.0.1";
    private boolean color = true;
    private boolean seedOnEmpty;

    public static AppConfig loadDefaults() {
        AppConfig config = new AppConfig();
        Properties properties = new Properties();
        try (InputStream in =
                AppConfig.class.getClassLoader().getResourceAsStream("application.properties")) {
            if (in != null) {
                properties.load(in);
            }
        } catch (IOException ignored) {
            // Fall back to field defaults.
        }
        Path local = Path.of("application.properties");
        if (Files.isRegularFile(local)) {
            try (InputStream in = Files.newInputStream(local)) {
                properties.load(in);
            } catch (IOException ignored) {
                // Keep classpath defaults.
            }
        }
        config.apply(properties);
        config.applyEnvironment();
        return config;
    }

    public void apply(Properties properties) {
        if (properties.containsKey("storage.backend")) {
            setStorageBackend(properties.getProperty("storage.backend"));
        }
        if (properties.containsKey("storage.data-dir")) {
            dataDir = Path.of(properties.getProperty("storage.data-dir"));
        }
        sqliteFile = properties.getProperty("storage.sqlite-file", sqliteFile);
        jsonFile = properties.getProperty("storage.json-file", jsonFile);
        backordersEnabled =
                Boolean.parseBoolean(
                        properties.getProperty(
                                "inventory.backorders-enabled",
                                Boolean.toString(backordersEnabled)));
        defaultLocation = properties.getProperty("inventory.default-location", defaultLocation);
        actor = properties.getProperty("inventory.actor", actor);
        deadStockDays =
                Integer.parseInt(
                        properties.getProperty(
                                "alerts.dead-stock-days", Integer.toString(deadStockDays)));
        webhookUrl = properties.getProperty("alerts.webhook-url", webhookUrl);
        if (properties.containsKey("alerts.log-file")) {
            alertLogFile = Path.of(properties.getProperty("alerts.log-file"));
        }
        serverPort =
                Integer.parseInt(
                        properties.getProperty("server.port", Integer.toString(serverPort)));
        serverHost = properties.getProperty("server.host", serverHost);
        color = Boolean.parseBoolean(properties.getProperty("cli.color", Boolean.toString(color)));
        seedOnEmpty =
                Boolean.parseBoolean(
                        properties.getProperty("seed.on-empty", Boolean.toString(seedOnEmpty)));
        if (alertLogFile.getParent() == null
                || alertLogFile.toString().startsWith("./data")
                || alertLogFile.toString().startsWith("data")) {
            alertLogFile = dataDir.resolve("alerts.log");
        }
    }

    public void applyEnvironment() {
        String noColor = System.getenv("NO_COLOR");
        if (noColor != null && !noColor.isBlank()) {
            color = false;
        }
        String backend = System.getenv("STOCKPILOT_STORAGE");
        if (backend != null && !backend.isBlank()) {
            setStorageBackend(backend);
        }
        String data = System.getenv("STOCKPILOT_DATA_DIR");
        if (data != null && !data.isBlank()) {
            dataDir = Path.of(data);
            alertLogFile = dataDir.resolve("alerts.log");
        }
    }

    public void setStorageBackend(String backend) {
        this.storageBackend = StorageBackend.valueOf(backend.trim().toUpperCase(Locale.ROOT));
    }

    public StorageBackend getStorageBackend() {
        return storageBackend;
    }

    public Path getDataDir() {
        return dataDir;
    }

    public void setDataDir(Path dataDir) {
        this.dataDir = dataDir;
        this.alertLogFile = dataDir.resolve("alerts.log");
    }

    public Path sqlitePath() {
        return dataDir.resolve(sqliteFile);
    }

    public Path jsonPath() {
        return dataDir.resolve(jsonFile);
    }

    public boolean isBackordersEnabled() {
        return backordersEnabled;
    }

    public void setBackordersEnabled(boolean backordersEnabled) {
        this.backordersEnabled = backordersEnabled;
    }

    public String getDefaultLocation() {
        return defaultLocation;
    }

    public String getActor() {
        return actor;
    }

    public void setActor(String actor) {
        this.actor = actor;
    }

    public int getDeadStockDays() {
        return deadStockDays;
    }

    public void setDeadStockDays(int deadStockDays) {
        this.deadStockDays = deadStockDays;
    }

    public String getWebhookUrl() {
        return webhookUrl;
    }

    public void setWebhookUrl(String webhookUrl) {
        this.webhookUrl = webhookUrl == null ? "" : webhookUrl;
    }

    public Path getAlertLogFile() {
        return alertLogFile;
    }

    public int getServerPort() {
        return serverPort;
    }

    public void setServerPort(int serverPort) {
        this.serverPort = serverPort;
    }

    public String getServerHost() {
        return serverHost;
    }

    public void setServerHost(String serverHost) {
        this.serverHost = serverHost;
    }

    public boolean isColor() {
        return color;
    }

    public void setColor(boolean color) {
        this.color = color;
    }

    public boolean isSeedOnEmpty() {
        return seedOnEmpty;
    }

    public void setSeedOnEmpty(boolean seedOnEmpty) {
        this.seedOnEmpty = seedOnEmpty;
    }
}
