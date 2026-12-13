package com.shopsphere.service;

import com.shopsphere.dao.CategoryDAO;
import com.shopsphere.dao.ProductDAO;
import com.shopsphere.model.Category;
import com.shopsphere.model.Product;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ProductServiceTest {
    @Test void rejectsInvalidInputBeforeDatabaseAccess() {
        var service = new ProductService();
        assertThrows(IllegalArgumentException.class, () -> service.browse("x".repeat(121), null, 1));
        assertThrows(IllegalArgumentException.class, () -> service.browse("", 0L, 1));
        assertThrows(IllegalArgumentException.class, () -> service.browse("", null, -1));
        assertThrows(IllegalArgumentException.class, () -> service.browse("", null, 1000001));
        assertThrows(IllegalArgumentException.class, () -> service.findById(0));
    }

    @Test void normalizesSearchAndClampsPageToLastPage() throws Exception {
        var products = new ProductDAO() {
            @Override public long count(String q, Long category) {
                assertEquals("coffee", q); assertEquals(2L, category); return 9;
            }
            @Override public List<Product> search(String q, Long category, int limit, int offset) {
                assertEquals("coffee", q); assertEquals(2L, category);
                assertEquals(6, limit); assertEquals(6, offset); return List.of();
            }
        };
        var categories = new CategoryDAO() {
            @Override public List<Category> findAll() { return List.of(new Category(2,"Home", "home")); }
        };
        var result = new ProductService(products, categories).browse("  coffee  ", 2L, 99);
        assertEquals(2, result.page()); assertEquals(2, result.pageCount()); assertEquals(9, result.total());
    }

    @Test void emptyCatalogHasOnePageAndZeroOffset() throws Exception {
        var products = new ProductDAO() {
            @Override public long count(String q, Long category) { assertEquals("",q); return 0; }
            @Override public List<Product> search(String q, Long category, int limit, int offset) {
                assertEquals(0,offset); return List.of();
            }
        };
        var categories = new CategoryDAO() { @Override public List<Category> findAll() { return List.of(); } };
        var result = new ProductService(products,categories).browse(null,null,3);
        assertEquals(1,result.page()); assertEquals(1,result.pageCount()); assertTrue(result.products().isEmpty());
    }
}
