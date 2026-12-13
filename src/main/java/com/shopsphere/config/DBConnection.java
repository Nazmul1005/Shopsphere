package com.shopsphere.config;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/** Environment configuration; callers own and close each connection. */
public final class DBConnection {
    private DBConnection() {}

    public static Connection getConnection() throws SQLException {
        String url = required("SHOPSPHERE_DB_URL");
        String user = required("SHOPSPHERE_DB_USER");
        String password = required("SHOPSPHERE_DB_PASSWORD");
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new SQLException("MySQL JDBC driver is missing", e);
        }
        return DriverManager.getConnection(url, user, password);
    }

    private static String required(String name) throws SQLException {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new SQLException("Missing database configuration: " + name);
        }
        return value;
    }
}
