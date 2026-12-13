package com.shopsphere.service;

import com.shopsphere.dao.CategoryDAO;
import com.shopsphere.dao.ReviewDAO;
import com.shopsphere.model.ProductReview;
import com.shopsphere.dao.ProductDAO;
import com.shopsphere.model.Category;
import com.shopsphere.model.Product;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public class ProductService {
    public static final int PAGE_SIZE = 6;
    private static final int REVIEWS_PER_PAGE = 5;
    private final ReviewDAO reviews = new ReviewDAO();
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

    public record ReviewPage(List<ProductReview> entries, long page, long pages, ReviewDAO.Editor editor) {}

    public ReviewPage reviewsFor(Product product, Long viewer, int requestedPage) throws SQLException {
        if (requestedPage < 1) throw new IllegalArgumentException("Choose a valid review page.");
        long pages = Math.max(1, (product.reviewCount() + REVIEWS_PER_PAGE - 1) / REVIEWS_PER_PAGE);
        long page = Math.min(requestedPage, pages);
        List<ProductReview> entries = product.reviewCount() == 0 ? List.of()
            : reviews.recent(product.id(), viewer, REVIEWS_PER_PAGE, (page - 1) * REVIEWS_PER_PAGE);
        var editor = viewer == null ? new ReviewDAO.Editor(false, Optional.empty()) : reviews.editor(product.id(), viewer);
        return new ReviewPage(entries, page, pages, editor);
    }

    public boolean saveReview(long productId, long userId, String rating, String body) throws SQLException {
        if (rating == null || !rating.matches("[1-5]")) throw new IllegalArgumentException("Choose a rating from 1 to 5 stars.");
        String text = body == null ? "" : body.replace("\r\n", "\n").strip();
        if (text.isBlank() || text.length() > 1000) throw new IllegalArgumentException("Write a review of 1 to 1,000 characters.");
        return reviews.save(productId, userId, Integer.parseInt(rating), text);
    }

    public record LandingContent(List<Product> featuredProducts, List<Category> categories) {}

    public record Catalog(List<Product> products, List<Category> categories, long total,
                          int page, int pageCount, String query, Long categoryId) {}
}
