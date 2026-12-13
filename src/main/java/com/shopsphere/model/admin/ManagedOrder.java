package com.shopsphere.model.admin;

public record ManagedOrder(com.shopsphere.model.Order order, String customerName, String customerEmail) {
    public com.shopsphere.model.Order getOrder() { return order; }
    public String getCustomerName() { return customerName; }
    public String getCustomerEmail() { return customerEmail; }
}
