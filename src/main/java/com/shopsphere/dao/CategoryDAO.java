package com.shopsphere.dao;

import com.shopsphere.config.DBConnection;
import com.shopsphere.model.Category;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class CategoryDAO {
    public List<Category> findAll() throws SQLException {
        try (var connection = DBConnection.getConnection();
             var statement = connection.prepareStatement("SELECT id,name,slug FROM categories ORDER BY name");
             var rows = statement.executeQuery()) {
            var categories = new ArrayList<Category>();
            while (rows.next()) categories.add(new Category(rows.getLong("id"), rows.getString("name"), rows.getString("slug")));
            return List.copyOf(categories);
        }
    }
}
