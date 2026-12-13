package com.shopsphere.model.admin;

public record ManagedCategory(long id, String name, String slug, long productCount, long version) {
    public long getId() { return id; }
    public String getName() { return name; }
    public String getSlug() { return slug; }
    public long getProductCount() { return productCount; }
    public long getVersion() { return version; }
}
