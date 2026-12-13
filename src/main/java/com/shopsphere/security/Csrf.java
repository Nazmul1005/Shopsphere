package com.shopsphere.security;

import jakarta.servlet.http.HttpSession;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

public final class Csrf {
    private static final String KEY = "csrfToken";
    private static final SecureRandom RANDOM = new SecureRandom();
    private Csrf() {}

    public static String token(HttpSession session) {
        synchronized (session) {
            var token = session.getAttribute(KEY);
            if (token instanceof String value) return value;
            return rotate(session);
        }
    }

    public static String rotate(HttpSession session) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        session.setAttribute(KEY, token);
        return token;
    }

    public static boolean isValid(HttpSession session, String submitted) {
        if (session == null || submitted == null || submitted.length() != 43) return false;
        Object expected = session.getAttribute(KEY);
        return expected instanceof String value && MessageDigest.isEqual(value.getBytes(StandardCharsets.US_ASCII), submitted.getBytes(StandardCharsets.US_ASCII));
    }
}
