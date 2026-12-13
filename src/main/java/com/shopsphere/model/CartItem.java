package com.shopsphere.model;

import java.math.BigDecimal;

/** A display snapshot refreshed from the database; it is never stored in the session. */
public record CartItem(Product product, int quantity) {
    public Product getProduct() { return product; }
    public int getQuantity() { return quantity; }
    public int getMaximumQuantity() { return Math.min(product.stock(), Cart.MAX_QUANTITY); }
    public BigDecimal getLineTotal() { return product.price().multiply(BigDecimal.valueOf(quantity)); }
}
