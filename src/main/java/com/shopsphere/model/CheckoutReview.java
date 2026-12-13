package com.shopsphere.model;

import java.io.Serializable;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record CheckoutReview(String token, long userId, long cartRevision, Instant createdAt,
                             List<CheckoutLine> items, Coupon coupon) implements Serializable {
    private static final SecureRandom RANDOM = new SecureRandom();
    public CheckoutReview { items = List.copyOf(items); }
    public static CheckoutReview create(long userId, long revision, List<CheckoutLine> items) {
        byte[] bytes = new byte[32]; RANDOM.nextBytes(bytes);
        return new CheckoutReview(Base64.getUrlEncoder().withoutPadding().encodeToString(bytes),userId,revision,Instant.now(),items,null);
    }
    public boolean expired(Instant now) {
        return createdAt.isAfter(now) || !createdAt.plus(Duration.ofMinutes(30)).isAfter(now);
    }
    public Map<Long,Integer> quantities() {
        var quantities = new LinkedHashMap<Long,Integer>();
        for (var item : items) quantities.put(item.productId(),item.quantity());
        return quantities;
    }
    public BigDecimal getSubtotal() {
        return items.stream().map(CheckoutLine::getLineTotal).reduce(new BigDecimal("0.00"),BigDecimal::add);
    }
    public CheckoutReview withCoupon(Coupon value) {
        return new CheckoutReview(token,userId,cartRevision,createdAt,items,value);
    }
    public Coupon getCoupon() { return coupon; }
    public BigDecimal getDiscount() { return coupon == null ? new BigDecimal("0.00") : coupon.discount(getSubtotal()); }
    public BigDecimal getTotal() { return getSubtotal().subtract(getDiscount()); }
    public int getTotalQuantity() { return items.stream().mapToInt(CheckoutLine::quantity).sum(); }
    public String getToken() { return token; }
    public List<CheckoutLine> getItems() { return items; }
}
