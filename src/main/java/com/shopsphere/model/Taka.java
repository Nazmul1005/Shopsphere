package com.shopsphere.model;

import java.math.BigDecimal;

/** Display earlier USD transactions at the same fixed rate as migration 010. */
public final class Taka {
    private static final BigDecimal PER_USD = BigDecimal.valueOf(122);

    private Taka() {}

    public static BigDecimal fromUsd(BigDecimal amount) {
        return amount.multiply(PER_USD);
    }
}
