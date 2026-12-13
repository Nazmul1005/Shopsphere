package com.shopsphere.service;

import com.shopsphere.dao.ProductDAO;
import com.shopsphere.model.Cart;
import com.shopsphere.model.CartItem;
import com.shopsphere.model.Product;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

public class CartService {
    private final ProductDAO products;
    public CartService() { this(new ProductDAO()); }
    public CartService(ProductDAO products) { this.products = products; }

    public String add(Cart cart, long productId, int quantity) throws SQLException {
        validateId(productId); validateQuantity(quantity);
        synchronized (cart) {
            int combined = cart.snapshot().getOrDefault(productId, 0) + quantity;
            validateQuantity(combined);
            Product product = available(productId);
            validateStock(product, combined);
            cart.put(productId, combined);
            return product.name() + " added to your cart.";
        }
    }

    public String update(Cart cart, long productId, int quantity) throws SQLException {
        validateId(productId); validateQuantity(quantity);
        synchronized (cart) {
            if (!cart.snapshot().containsKey(productId))
                throw new IllegalArgumentException("That item is no longer in your cart.");
            Product product = available(productId);
            validateStock(product, quantity);
            cart.put(productId, quantity);
            return "Your quantity has been updated.";
        }
    }

    public String remove(Cart cart, long productId) {
        validateId(productId);
        synchronized (cart) {
            cart.remove(productId);
            return "Item removed from your cart.";
        }
    }
    public String clear(Cart cart) {
        cart.clear();
        return "Your cart is now empty.";
    }

    /** Reconcile stock and availability; failed database reads leave session contents intact. */
    public Summary view(Cart cart) throws SQLException {
        synchronized (cart) {
            var refreshed = new LinkedHashMap<Long, Integer>();
            var items = new ArrayList<CartItem>();
            var notices = new ArrayList<String>();
            BigDecimal subtotal = new BigDecimal("0.00");
            int totalQuantity = 0;
            for (var entry : cart.snapshot().entrySet()) {
                var found = products.findById(entry.getKey());
                if (found.isEmpty()) {
                    notices.add("An unavailable product was removed from your cart.");
                    continue;
                }
                Product product = found.get();
                if (product.stock() == 0) {
                    notices.add(product.name() + " was removed because it is out of stock.");
                    continue;
                }
                int quantity = Math.min(entry.getValue(), Math.min(product.stock(), Cart.MAX_QUANTITY));
                if (quantity != entry.getValue())
                    notices.add(product.name() + " quantity was reduced to " + quantity + " to match current stock.");
                var item = new CartItem(product, quantity);
                refreshed.put(product.id(), quantity);
                items.add(item);
                subtotal = subtotal.add(item.getLineTotal());
                totalQuantity += quantity;
            }
            cart.replace(refreshed);
            return new Summary(List.copyOf(items), subtotal, totalQuantity, List.copyOf(notices));
        }
    }

    private Product available(long id) throws SQLException {
        return products.findById(id).orElseThrow(() -> new IllegalArgumentException("This product is no longer available."));
    }
    private void validateId(long id) {
        if (id <= 0) throw new IllegalArgumentException("Choose a valid product.");
    }
    private void validateQuantity(int quantity) {
        if (quantity < 1 || quantity > Cart.MAX_QUANTITY)
            throw new IllegalArgumentException("Choose a quantity between 1 and " + Cart.MAX_QUANTITY + ".");
    }
    private void validateStock(Product product, int quantity) {
        if (product.stock() < quantity)
            throw new IllegalArgumentException(product.stock() == 0 ? "This product is out of stock." : "Only " + product.stock() + " of this product are currently available.");
    }

    public record Summary(List<CartItem> items, BigDecimal subtotal, int totalQuantity, List<String> notices) {}
}
