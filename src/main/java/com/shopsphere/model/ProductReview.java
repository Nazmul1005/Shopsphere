package com.shopsphere.model;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public record ProductReview(int rating, String body, LocalDate date, boolean own) {
    public int getRating() { return rating; }
    public String getBody() { return body; }
    public String getDate() { return date.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)); }
    public boolean isOwn() { return own; }
}
