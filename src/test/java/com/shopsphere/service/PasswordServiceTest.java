package com.shopsphere.service;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PasswordServiceTest {
    private final PasswordService passwords = new PasswordService();
    @Test void hashesWithIndependentSaltsAndVerifiesWithoutTrimming() {
        String password = "  correct horse battery  ";
        String first = passwords.hash(password), second = passwords.hash(password);
        assertTrue(first.startsWith("$2a$12$")); assertEquals(60, first.length());
        assertNotEquals(first, second); assertTrue(passwords.matches(password, first));
        assertFalse(passwords.matches(password.strip(), first));
        assertFalse(passwords.matches("wrong password", first));
    }
    @Test void refusesSilentBcryptTruncationIncludingMultibytePasswords() {
        String boundary = "é".repeat(36);
        String hash = passwords.hash(boundary);
        assertTrue(passwords.matches(boundary, hash));
        assertThrows(IllegalArgumentException.class, () -> passwords.hash(boundary + "!"));
        assertFalse(passwords.matches(boundary + "!", hash));
        assertThrows(IllegalArgumentException.class, () -> passwords.hash("x".repeat(73)));
    }
    @Test void rejectsShortNullAndNulPasswordsAndMalformedHashes() {
        assertThrows(IllegalArgumentException.class, () -> passwords.hash("short"));
        assertThrows(IllegalArgumentException.class, () -> passwords.hash(null));
        assertThrows(IllegalArgumentException.class, () -> passwords.hash("longpassword" + (char)0));
        assertFalse(passwords.matches("valid password", "broken hash"));
        assertFalse(passwords.matches(null, "broken hash"));
    }
}
