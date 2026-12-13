package com.shopsphere.model;

/** Safe account data: credentials never belong in views or sessions. */
public record User(long id, String name, String email, String role, boolean active) {
    public long getId() { return id; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public String getRole() { return role; }
    public boolean isActive() { return active; }
    public boolean isAdmin() { return "ADMIN".equals(role); }
}
