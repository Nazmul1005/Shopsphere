package com.shopsphere.service;

import com.shopsphere.dao.CategoryDAO;
import com.shopsphere.dao.ProductDAO;
import com.shopsphere.model.Category;
import com.shopsphere.model.Product;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public class ProductService {
    public static final int PAGE_SIZE = 6;
    private final ProductDAO products;
    private final CategoryDAO categories;
    public ProductService() { this(new ProductDAO(), new CategoryDAO()); }
    public ProductService(ProductDAO products, CategoryDAO categories) {
        this.products = products; this.categories = categories;
    }

    public Catalog browse(String query, Long categoryId, int page) throws SQLException {
        String search = query == null ? "" : query.strip();
        if (search.length() > 120) throw new IllegalArgumentException("Search must be 120 characters or fewer.");
        if (categoryId != null && categoryId <= 0) throw new IllegalArgumentException("Choose a valid category.");
        if (page < 1 || page > 1000000) throw new IllegalArgumentException("Choose a valid page.");
        long total = products.count(search, categoryId);
        int pageCount = (int) Math.max(1, (total + PAGE_SIZE - 1) / PAGE_SIZE);
        int current = Math.min(page, pageCount);
        return new Catalog(products.search(search, categoryId, PAGE_SIZE, (current - 1) * PAGE_SIZE), categories.findAll(), total, current, pageCount, search, categoryId);
    }

    public LandingContent landingContent() throws SQLException {
        return new LandingContent(products.findFeatured(3), categories.findAll());
    }

    public Optional<Product> findById(long id) throws SQLException {
        if (id <= 0) throw new IllegalArgumentException("Choose a valid product.");
        return products.findById(id);
    }

    public record LandingContent(List<Product> featuredProducts, List<Category> categories) {}

    public record Catalog(List<Product> products, List<Category> categories, long total,
                          int page, int pageCount, String query, Long categoryId) {}
}
