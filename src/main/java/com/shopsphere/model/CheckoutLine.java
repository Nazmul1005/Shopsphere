package com.shopsphere.model;

import java.io.Serializable;
import java.math.BigDecimal;

/** A server-created price quote, rechecked against locked product rows on placement. */
public record CheckoutLine(long productId, String productName, BigDecimal unitPrice, int quantity) implements Serializable {
    public long getProductId() { return productId; }
    public String getProductName() { return productName; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public int getQuantity() { return quantity; }
    public BigDecimal getLineTotal() { return unitPrice.multiply(BigDecimal.valueOf(quantity)); }
}
