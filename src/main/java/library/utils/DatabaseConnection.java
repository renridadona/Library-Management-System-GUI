package main.java.library.utils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Creates JDBC connections to the PostgreSQL database.
 *
 * <p>
 * Connection details are loaded from {@code database/local.properties}, which
 * is excluded from version control.
 * </p>
 */
public final class DatabaseConnection {

    private static final Path CONFIG_PATH = Path.of("database", "local.properties");

    private DatabaseConnection() {
        // Utility class; do not instantiate.
    }

    /**
     * Opens PostgreSQL using credentials from the ignored local properties file.
     */
    public static Connection getConnection() throws SQLException {
        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(CONFIG_PATH)) {
            properties.load(input);
        } catch (IOException exception) {
            throw new SQLException("Database configuration is unavailable at " + CONFIG_PATH + ". "
                    + "Copy database/local.properties.example and fill in local values.", exception);
        }

        String url = requiredProperty(properties, "db.url");
        String username = requiredProperty(properties, "db.user");
        String password = requiredProperty(properties, "db.password");
        return DriverManager.getConnection(url, username, password);
    }

    private static String requiredProperty(Properties properties, String name) throws SQLException {
        String value = properties.getProperty(name);
        if (value == null || value.isBlank()) {
            throw new SQLException("Required database property is missing: " + name);
        }
        return value.trim();
    }
}
