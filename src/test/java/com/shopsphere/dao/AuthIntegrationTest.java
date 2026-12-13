package com.shopsphere.dao;

import com.shopsphere.config.DBConnection;
import com.shopsphere.service.UserService;
import java.util.UUID;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class AuthIntegrationTest {
    @BeforeAll static void isolatedDatabaseOnly() {
        assumeTrue("1".equals(System.getenv("SHOPSPHERE_TEST_DB")));
        assertTrue(System.getenv("SHOPSPHERE_DB_URL").contains("/shopsphere_test?"));
    }
    @Test void registrationHashesPasswordsNormalizesEmailAndForcesCustomerRole() throws Exception {
        String email="auth-"+UUID.randomUUID()+"@example.test";
        var service=new UserService();
        try {
            var user=service.register("  New Customer  ",email.toUpperCase(),"a strong password","a strong password");
            assertEquals(email,user.email());assertEquals("New Customer",user.name());
            assertEquals("CUSTOMER",user.role());assertTrue(user.active());
            var stored=new UserDAO().findCredentialsByEmail(email).orElseThrow();
            assertTrue(stored.passwordHash().startsWith("$2a$12$")); assertEquals(60,stored.passwordHash().length());
            assertEquals("Credentials[redacted]",stored.toString());
            assertTrue(service.authenticate(email.toUpperCase(),"a strong password").isPresent());
            assertTrue(service.authenticate(email,"incorrect password").isEmpty());
            assertTrue(service.authenticate("unknown-"+email,"incorrect password").isEmpty());
            assertThrows(UserService.DuplicateEmailException.class,()->service.register("Duplicate",email.toUpperCase(),"a strong password","a strong password"));
        } finally { delete(email); }
    }
    @Test void deactivatedAccountCannotAuthenticateOrRemainActive() throws Exception {
        String email="auth-"+UUID.randomUUID()+"@example.test";
        var service=new UserService();
        try {
            var user=service.register("Customer",email,"a strong password","a strong password");
            try(var c=DBConnection.getConnection();var s=c.prepareStatement("UPDATE users SET active=FALSE WHERE id=?")) {
                s.setLong(1,user.id());s.executeUpdate();
            }
            assertTrue(service.authenticate(email,"a strong password").isEmpty());
            assertTrue(service.findActiveById(user.id()).isEmpty());
        } finally { delete(email); }
    }
    private void delete(String email) throws Exception {
        try(var c=DBConnection.getConnection();var s=c.prepareStatement("DELETE FROM users WHERE email=?")) {
            s.setString(1,email);s.executeUpdate();
        }
    }
}
