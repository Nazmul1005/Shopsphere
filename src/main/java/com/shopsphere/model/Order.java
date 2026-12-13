package com.shopsphere.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public record Order(long id, long userId, String status, String currency,
                    BigDecimal total, LocalDateTime createdAt, PaymentMethod paymentMethod,
                    String couponCode, BigDecimal discount) {
    public String getCouponCode() { return couponCode; }
    public BigDecimal getDiscount() { return discount; }
    public BigDecimal getSubtotal() { return total.add(discount); }
    public PaymentMethod getPaymentMethod() { return paymentMethod; }
    public String getPaymentMethodLabel() { return total.signum() == 0 ? "No payment due" : paymentMethod == null ? "Not recorded" : paymentMethod.getLabel(); }
    public long getId() { return id; }
    public long getUserId() { return userId; }
    public String getStatus() { return status; }
    public String getCurrency() { return currency; }
    public BigDecimal getTotal() { return total; }
    public String getPlacedAt() { return createdAt.format(DateTimeFormatter.ofPattern("MMM d, yyyy 'at' HH:mm",Locale.US)); }
    public String getStatusLabel() {
        return switch(status) {
            case "PENDING" -> "Pending"; case "PROCESSING" -> "Processing"; case "SHIPPED" -> "Shipped";
            case "DELIVERED" -> "Delivered"; case "CANCELLED" -> "Cancelled"; default -> status;
        };
    }
    public int getStatusStep() {
        return switch(status) { case "PROCESSING" -> 1; case "SHIPPED" -> 2; case "DELIVERED" -> 3; default -> 0; };
    }
}
