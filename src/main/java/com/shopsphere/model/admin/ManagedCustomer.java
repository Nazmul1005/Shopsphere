package com.shopsphere.model.admin;

public record ManagedCustomer(long id, String name, String email, boolean active, long orderCount) {
    public long getId() { return id; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public boolean isActive() { return active; }
    public long getOrderCount() { return orderCount; }
}
