package com.shopsphere.model;

import java.io.Serializable;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

public record Coupon(String code, int percentOff, boolean active) implements Serializable {
    public Coupon {
        code = normalize(code);
        if (percentOff < 1 || percentOff > 100)
            throw new IllegalArgumentException("Enter a discount between 1 and 100 percent.");
    }

    public static String normalize(String input) {
        String code = input == null ? "" : input.strip();
        if (!code.matches("[a-zA-Z0-9_-]{1,32}"))
            throw new IllegalArgumentException("Enter a coupon code of up to 32 letters, numbers, hyphens or underscores.");
        return code.toUpperCase(Locale.ROOT);
    }

    public BigDecimal discount(BigDecimal subtotal) {
        return subtotal.multiply(BigDecimal.valueOf(percentOff, 2)).setScale(2, RoundingMode.HALF_UP);
    }

    public String getCode() { return code; }
    public int getPercentOff() { return percentOff; }
    public boolean isActive() { return active; }
}
