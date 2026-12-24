package com.example.inventory.repository.sqlite;

import com.example.inventory.model.DomainException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/** Applies numbered SQLite schema migrations tracked in {@code schema_version}. */
public final class SchemaMigrator {

    public static final int CURRENT_VERSION = 1;

    private SchemaMigrator() {}

    public static void migrate(Connection connection) {
        try (Statement statement = connection.createStatement()) {
            statement.execute(
                    "CREATE TABLE IF NOT EXISTS schema_version (version INTEGER NOT NULL)");
            int version = currentVersion(connection);
            if (version < 1) {
                executeScript(connection, readResource("/db/schema-v1.sql"));
                statement.execute("DELETE FROM schema_version");
                statement.execute("INSERT INTO schema_version(version) VALUES (1)");
            }
        } catch (SQLException | IOException ex) {
            throw new DomainException("Failed to migrate SQLite schema", ex);
        }
    }

    public static int currentVersion(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet rs = statement.executeQuery("SELECT MAX(version) FROM schema_version")) {
            if (rs.next()) {
                int value = rs.getInt(1);
                return rs.wasNull() ? 0 : value;
            }
            return 0;
        }
    }

    private static void executeScript(Connection connection, String script) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            for (String raw : script.split(";")) {
                String sql = raw.trim();
                if (!sql.isEmpty()) {
                    statement.execute(sql);
                }
            }
        }
    }

    private static String readResource(String path) throws IOException {
        try (InputStream in = SchemaMigrator.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IOException("Missing schema resource " + path);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
