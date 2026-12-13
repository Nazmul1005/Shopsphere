package com.shopsphere.model;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

public record ShippingDetails(String recipient, String phone, String line1, String line2,
                              String city, String region, String postalCode, String countryCode) {
    private static final Set<String> COUNTRIES = Arrays.stream(Locale.getISOCountries()).collect(Collectors.toUnmodifiableSet());
    public ShippingDetails {
        recipient = value(recipient); phone = value(phone); line1 = value(line1); line2 = value(line2);
        city = value(city); region = value(region); postalCode = value(postalCode); countryCode = value(countryCode);
    }
    private static String value(String value) { return value == null ? "" : value; }
    public ShippingDetails validated() {
        String cleanPhone = field(phone, "Phone number", 30, true);
        long digits = cleanPhone.chars().filter(Character::isDigit).count();
        if (!cleanPhone.matches("[+0-9() .-]+") || digits < 7 || digits > 15)
            throw new IllegalArgumentException("Enter a phone number with 7 to 15 digits.");
        String country = field(countryCode, "Country", 2, true).toUpperCase(Locale.ROOT);
        if (!COUNTRIES.contains(country)) throw new IllegalArgumentException("Choose a valid shipping country.");
        return new ShippingDetails(field(recipient,"Recipient name",100,true),cleanPhone,
            field(line1,"Street address",200,true),field(line2,"Apartment or suite",200,false),
            field(city,"City",100,true),field(region,"State or region",100,false),
            field(postalCode,"Postal code",20,true),country);
    }
    private static String field(String value, String label, int maximum, boolean required) {
        String cleaned = value.strip();
        if ((required && cleaned.isEmpty()) || cleaned.length() > maximum || cleaned.codePoints().anyMatch(Character::isISOControl))
            throw new IllegalArgumentException(label + " must contain " + (required ? "1" : "0") + " to " + maximum + " characters.");
        return cleaned;
    }
    public String getRecipient() { return recipient; }
    public String getPhone() { return phone; }
    public String getLine1() { return line1; }
    public String getLine2() { return line2; }
    public String getCity() { return city; }
    public String getRegion() { return region; }
    public String getPostalCode() { return postalCode; }
    public String getCountryCode() { return countryCode; }
}
