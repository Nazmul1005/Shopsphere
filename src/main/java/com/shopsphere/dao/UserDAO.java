package com.shopsphere.dao;

import com.shopsphere.config.DBConnection;
import com.shopsphere.model.User;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Optional;

public class UserDAO {
    public Optional<User> findById(long id) throws SQLException {
        try (var connection = DBConnection.getConnection();
             var statement = connection.prepareStatement("SELECT id,name,email,role,active FROM users WHERE id=?")) {
            statement.setLong(1, id);
            try (var rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(map(rows)) : Optional.empty();
            }
        }
    }

    /** Credentials are used only by UserService and never sent to a JSP. */
    public Optional<Credentials> findCredentialsByEmail(String email) throws SQLException {
        try (var connection = DBConnection.getConnection();
             var statement = connection.prepareStatement("SELECT id,name,email,role,active,password_hash FROM users WHERE email=?")) {
            statement.setString(1, email);
            try (var rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(new Credentials(map(rows), rows.getString("password_hash"))) : Optional.empty();
            }
        }
    }

    /** Role is fixed server-side; duplicate emails are rejected atomically by MySQL. */
    public User createCustomer(String name, String email, String passwordHash) throws SQLException {
        try (var connection = DBConnection.getConnection();
             var statement = connection.prepareStatement("INSERT INTO users(name,email,password_hash,role,active) VALUES (?,?,?,'CUSTOMER',TRUE)", Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, name);
            statement.setString(2, email);
            statement.setString(3, passwordHash);
            statement.executeUpdate();
            try (var keys = statement.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("Account ID was not returned");
                return new User(keys.getLong(1), name, email, "CUSTOMER", true);
            }
        }
    }

    private User map(ResultSet rows) throws SQLException {
        return new User(rows.getLong("id"), rows.getString("name"), rows.getString("email"), rows.getString("role"), rows.getBoolean("active"));
    }

    public record Credentials(User user, String passwordHash) {
        @Override public String toString() { return "Credentials[redacted]"; }
    }
}
