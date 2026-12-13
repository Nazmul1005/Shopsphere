package com.shopsphere.model.admin;

public record ManagedProduct(long id, long categoryId, String categoryName, String name, String description, String photoKey, java.math.BigDecimal price, int stock, boolean active, long version) {
    public String getPhotoKey() { return photoKey; }
    public long getId() { return id; }
    public long getCategoryId() { return categoryId; }
    public String getCategoryName() { return categoryName; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public java.math.BigDecimal getPrice() { return price; }
    public int getStock() { return stock; }
    public boolean isActive() { return active; }
    public long getVersion() { return version; }
}
