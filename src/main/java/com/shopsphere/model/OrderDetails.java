package com.shopsphere.model;

import java.util.List;

public record OrderDetails(Order order, ShippingDetails shipping, List<OrderItem> items) {
    public OrderDetails { items = List.copyOf(items); }
    public Order getOrder() { return order; }
    public ShippingDetails getShipping() { return shipping; }
    public List<OrderItem> getItems() { return items; }
}
