package com.shopsphere.dao;

import com.shopsphere.config.DBConnection;
import com.shopsphere.model.Product;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ProductDAO {
    private static final String SELECT = "SELECT p.id,p.category_id,c.name AS category_name,p.name,p.description,p.photo_key,p.price,p.stock, "
        + "(SELECT COUNT(*) FROM product_reviews r WHERE r.product_id=p.id) AS review_count, "
        + "(SELECT ROUND(AVG(r.rating),1) FROM product_reviews r WHERE r.product_id=p.id) AS average_rating FROM products p JOIN categories c ON c.id=p.category_id";
    private static final String FILTER = " WHERE p.active=TRUE AND (? IS NULL OR p.category_id=?) AND (p.name LIKE ? ESCAPE '!' OR p.description LIKE ? ESCAPE '!')";

    public List<Product> search(String query, Long categoryId, int limit, int offset) throws SQLException {
        try (var connection = DBConnection.getConnection();
             var statement = connection.prepareStatement(SELECT + FILTER + " ORDER BY p.id LIMIT ? OFFSET ?")) {
            bindFilter(statement, query, categoryId);
            statement.setInt(5, limit);
            statement.setInt(6, offset);
            try (var rows = statement.executeQuery()) {
                var products = new ArrayList<Product>();
                while (rows.next()) products.add(map(rows));
                return List.copyOf(products);
            }
        }
    }

    public long count(String query, Long categoryId) throws SQLException {
        try (var connection = DBConnection.getConnection();
             var statement = connection.prepareStatement("SELECT COUNT(*) FROM products p" + FILTER)) {
            bindFilter(statement, query, categoryId);
            try (var rows = statement.executeQuery()) { rows.next(); return rows.getLong(1); }
        }
    }

    public Optional<Product> findById(long id) throws SQLException {
        try (var connection = DBConnection.getConnection();
             var statement = connection.prepareStatement(SELECT + " WHERE p.id=? AND p.active=TRUE")) {
            statement.setLong(1, id);
            try (var rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(map(rows)) : Optional.empty();
            }
        }
    }

    /** One in-stock storefront pick per category for the landing page. */
    public List<Product> findFeatured(int limit) throws SQLException {
        String featured = "SELECT " + SELECT.substring(7) + " WHERE p.active=TRUE AND p.stock>0 AND p.id=(SELECT p2.id FROM products p2 WHERE p2.category_id=p.category_id AND p2.active=TRUE AND p2.stock>0 ORDER BY p2.id LIMIT 1) ORDER BY p.category_id LIMIT ?";
        try (var connection = DBConnection.getConnection(); var statement = connection.prepareStatement(featured)) {
            statement.setInt(1, limit);
            try (var rows = statement.executeQuery()) {
                var products = new ArrayList<Product>();
                while (rows.next()) products.add(map(rows));
                return List.copyOf(products);
            }
        }
    }

    public Optional<CheckoutProduct> lockForCheckout(java.sql.Connection connection, long id) throws SQLException {
        try(var s=connection.prepareStatement("SELECT id,name,price,stock,active FROM products WHERE id=? FOR UPDATE")) {
            s.setLong(1,id);
            try(var r=s.executeQuery()) {
                return r.next() ? Optional.of(new CheckoutProduct(r.getLong("id"),r.getString("name"),r.getBigDecimal("price"),r.getInt("stock"),r.getBoolean("active"))) : Optional.empty();
            }
        }
    }
    public boolean decrementStock(java.sql.Connection connection,long id,int quantity) throws SQLException {
        try(var s=connection.prepareStatement("UPDATE products SET stock=stock-?,version=version+1 WHERE id=? AND stock>=? AND active=TRUE")) {
            s.setInt(1,quantity);s.setLong(2,id);s.setInt(3,quantity);return s.executeUpdate()==1;
        }
    }
    public record CheckoutProduct(long id,String name,java.math.BigDecimal price,int stock,boolean active) {}

    private void bindFilter(PreparedStatement statement, String query, Long categoryId) throws SQLException {
        statement.setObject(1, categoryId, java.sql.Types.BIGINT);
        statement.setObject(2, categoryId, java.sql.Types.BIGINT);
        String pattern = "%" + query.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
        statement.setString(3, pattern);
        statement.setString(4, pattern);
    }

    private Product map(ResultSet rows) throws SQLException {
        return new Product(rows.getLong("id"), rows.getLong("category_id"), rows.getString("category_name"),
            rows.getString("name"), rows.getString("description"), rows.getString("photo_key"), rows.getBigDecimal("price"), rows.getInt("stock"),
            rows.getLong("review_count"), rows.getBigDecimal("average_rating"));
    }
}
