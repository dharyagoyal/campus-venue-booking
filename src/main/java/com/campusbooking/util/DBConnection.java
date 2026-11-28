package com.campusbooking.util;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Utility class for creating JDBC connections to the MySQL database.
 * Reads connection settings from {@code db.properties} in the project root.
 */
public final class DBConnection {

    private static final String PROPERTIES_FILE = "db.properties";

    private DBConnection() {
        // Utility class; prevent instantiation.
    }

    /**
     * Opens and returns a new {@link Connection} using credentials from {@code db.properties}.
     * Callers are responsible for closing the returned connection (for example, with try-with-resources).
     *
     * @return an active JDBC connection
     * @throws SQLException if {@code db.properties} cannot be read, is missing required keys,
     *                      or the database connection fails
     */
    public static Connection getConnection() throws SQLException {
        Properties props = loadProperties();

        String url = props.getProperty("db.url", "").trim();
        String username = props.getProperty("db.username", "").trim();
        String password = props.getProperty("db.password", "");

        if (url.isEmpty() || username.isEmpty()) {
            throw new SQLException(
                    "db.properties is missing 'db.url' or 'db.username'. "
                            + "Copy db.properties.example to db.properties and fill in your credentials.");
        }

        return DriverManager.getConnection(url, username, password);
    }

    private static Properties loadProperties() throws SQLException {
        Properties props = new Properties();
        try (InputStream input = new FileInputStream(PROPERTIES_FILE)) {
            props.load(input);
            return props;
        } catch (IOException e) {
            throw new SQLException(
                    "Could not read '" + PROPERTIES_FILE + "'. "
                            + "Copy db.properties.example to db.properties in the project root and set your MySQL credentials.",
                    e);
        }
    }
}
