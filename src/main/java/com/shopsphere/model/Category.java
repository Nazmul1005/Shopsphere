package com.shopsphere.model;

public record Category(long id, String name, String slug) {
    public long getId() { return id; }
    public String getName() { return name; }
    public String getSlug() { return slug; }
}
