package com.shopsphere.service;

import com.shopsphere.dao.UserDAO;
import com.shopsphere.model.User;
import java.sql.SQLException;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

public class UserService {
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private final UserDAO users;
    private final PasswordService passwords;
    // Unknown accounts still perform the same expensive password verification.
    private static final String DUMMY_HASH = new PasswordService().hash("ShopSphere-dummy-password-only");

    public UserService() { this(new UserDAO(), new PasswordService()); }
    public UserService(UserDAO users, PasswordService passwords) {
        this.users = users; this.passwords = passwords;
    }

    public User register(String name, String email, String password, String confirmation) throws SQLException {
        String cleanName = name == null ? "" : name.strip();
        if (cleanName.isEmpty() || cleanName.length() > 100 || cleanName.codePoints().anyMatch(Character::isISOControl))
            throw new IllegalArgumentException("Enter a name of 1 to 100 characters.");
        String cleanEmail = normalizeEmail(email);
        if (!isValidEmail(cleanEmail)) throw new IllegalArgumentException("Enter a valid email address of at most 254 characters.");
        if (password == null || !password.equals(confirmation)) throw new IllegalArgumentException("Your passwords do not match.");
        String hash = passwords.hash(password);
        try { return users.createCustomer(cleanName, cleanEmail, hash); }
        catch (SQLException e) {
            if (e.getErrorCode() == 1062) throw new DuplicateEmailException();
            throw e;
        }
    }

    public Optional<User> authenticate(String email, String password) throws SQLException {
        String cleanEmail = normalizeEmail(email);
        if (!isValidEmail(cleanEmail) || !passwords.isSupported(password)) return Optional.empty();
        var credentials = users.findCredentialsByEmail(cleanEmail);
        boolean matches = passwords.matches(password, credentials.map(UserDAO.Credentials::passwordHash).orElse(DUMMY_HASH));
        return matches ? credentials.map(UserDAO.Credentials::user).filter(User::active) : Optional.empty();
    }

    public Optional<User> findActiveById(long id) throws SQLException {
        return users.findById(id).filter(User::active);
    }

    private String normalizeEmail(String email) {
        return email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
    }
    private boolean isValidEmail(String email) {
        return email.length() <= 254 && EMAIL.matcher(email).matches() && email.codePoints().noneMatch(Character::isISOControl);
    }

    public static class DuplicateEmailException extends IllegalArgumentException {
        public DuplicateEmailException() { super("We could not create an account with those details. If you registered before, try signing in."); }
    }
}
