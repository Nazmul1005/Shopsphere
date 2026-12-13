package com.shopsphere.model;

import java.math.BigDecimal;

public record OrderItem(long id, long orderId, long productId, String productName,
                        BigDecimal unitPrice, int quantity, boolean productActive) {
    public boolean isProductActive() { return productActive; }
    public long getProductId() { return productId; }
    public String getProductName() { return productName; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public int getQuantity() { return quantity; }
    public BigDecimal getLineTotal() { return unitPrice.multiply(BigDecimal.valueOf(quantity)); }
}
