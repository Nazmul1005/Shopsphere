package com.shopsphere.service;

import java.nio.charset.StandardCharsets;
import org.mindrot.jbcrypt.BCrypt;

public class PasswordService {
    private static final int COST = 12;

    public boolean isSupported(String password) {
        return password != null && !password.isEmpty() && password.indexOf(0) < 0
            && password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }

    public String hash(String password) {
        if (!isSupported(password) || password.codePointCount(0, password.length()) < 10)
            throw new IllegalArgumentException("Use at least 10 characters and at most 72 UTF-8 bytes for your password.");
        return BCrypt.hashpw(password, BCrypt.gensalt(COST));
    }

    public boolean matches(String password, String hash) {
        if (!isSupported(password) || hash == null) return false;
        try { return BCrypt.checkpw(password, hash); }
        catch (IllegalArgumentException e) { return false; }
    }
}
