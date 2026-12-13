package com.shopsphere.model;

public record Address(long id, long userId, String recipient, String phone,
                      String line1, String line2, String city, String region,
                      String postalCode, String countryCode) {}
