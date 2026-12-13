package com.shopsphere.model;

public enum PaymentMethod {
    COD("Cash on Delivery"),
    BKASH("bKash"),
    NAGAD("Nagad");

    private final String label;

    PaymentMethod(String label) { this.label = label; }
    public String getCode() { return name(); }
    public String getLabel() { return label; }

    public static PaymentMethod fromForm(String code) {
        for (var method : values()) {
            if (method.name().equals(code)) return method;
        }
        throw new IllegalArgumentException("Choose a payment method.");
    }
}
