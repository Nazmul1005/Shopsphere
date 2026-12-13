package com.shopsphere.model;

import java.math.BigDecimal;

public record Product(long id, long categoryId, String categoryName, String name,
                      String description, String photoKey, BigDecimal price, int stock) {
    public String getPhotoKey() { return photoKey; }
    public long getId() { return id; }
    public long getCategoryId() { return categoryId; }
    public String getCategoryName() { return categoryName; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public BigDecimal getPrice() { return price; }
    public int getStock() { return stock; }
}
