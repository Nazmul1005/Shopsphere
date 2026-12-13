package com.shopsphere.dao;

import com.shopsphere.config.DBConnection;
import com.shopsphere.model.ProductReview;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ReviewDAO {
    private static final String DELIVERED = """
        SELECT 1 FROM orders o JOIN order_items i ON i.order_id=o.id
        WHERE o.user_id=? AND i.product_id=? AND o.status='DELIVERED'
        """;

    public List<ProductReview> recent(long productId, Long viewer, int limit, long offset) throws SQLException {
        String sql = """
            SELECT user_id, rating, body, updated_at FROM product_reviews
            WHERE product_id=? ORDER BY updated_at DESC, user_id DESC LIMIT ? OFFSET ?
            """;
        try (var connection = DBConnection.getConnection(); var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, productId);
            statement.setInt(2, limit);
            statement.setLong(3, offset);
            try (var rows = statement.executeQuery()) {
                var reviews = new ArrayList<ProductReview>();
                while (rows.next()) reviews.add(map(rows, viewer != null && viewer == rows.getLong("user_id")));
                return List.copyOf(reviews);
            }
        }
    }

    public record Editor(boolean eligible, Optional<ProductReview> existing) {}

    public Editor editor(long productId, long userId) throws SQLException {
        String sql = "SELECT r.rating,r.body,r.updated_at FROM products p "
            + "LEFT JOIN product_reviews r ON r.product_id=p.id AND r.user_id=? "
            + "WHERE p.id=? AND p.active=TRUE AND EXISTS (" + DELIVERED + ")";
        try (var connection = DBConnection.getConnection(); var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            statement.setLong(2, productId);
            statement.setLong(3, userId);
            statement.setLong(4, productId);
            try (var rows = statement.executeQuery()) {
                if (!rows.next()) return new Editor(false, Optional.empty());
                return new Editor(true, rows.getObject("rating") == null ? Optional.empty() : Optional.of(map(rows, true)));
            }
        }
    }

    // Check delivery in the write itself, even if the form was opened earlier.
    public boolean save(long productId, long userId, int rating, String body) throws SQLException {
        String sql = "INSERT INTO product_reviews (product_id,user_id,rating,body) "
            + "SELECT p.id,?,?,? FROM products p WHERE p.id=? AND p.active=TRUE AND EXISTS (" + DELIVERED + ") "
            + "ON DUPLICATE KEY UPDATE rating=?,body=?";
        try (var connection = DBConnection.getConnection(); var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            statement.setInt(2, rating);
            statement.setString(3, body);
            statement.setLong(4, productId);
            statement.setLong(5, userId);
            statement.setLong(6, productId);
            statement.setInt(7, rating);
            statement.setString(8, body);
            return statement.executeUpdate() > 0;
        }
    }

    private ProductReview map(ResultSet rows, boolean own) throws SQLException {
        return new ProductReview(rows.getInt("rating"), rows.getString("body"),
            rows.getObject("updated_at", LocalDate.class), own);
    }
}
