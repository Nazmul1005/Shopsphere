package com.shopsphere.service;

import com.shopsphere.dao.UserDAO;
import com.shopsphere.model.User;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class UserServiceTest {
    @Test void validatesBeforeWritingAndNormalizesIdentityWithoutChangingPasswords() throws Exception {
        var dao = new UserDAO() {
            @Override public User createCustomer(String name, String email, String hash) {
                assertEquals("Customer", name); assertEquals("hello@example.test", email);
                assertTrue(new PasswordService().matches("  strong password  ", hash));
                return new User(1, name, email, "CUSTOMER", true);
            }
        };
        var service = new UserService(dao, new PasswordService());
        assertEquals("hello@example.test", service.register(" Customer "," HELLO@Example.Test ","  strong password  ","  strong password  ").email());
        assertThrows(IllegalArgumentException.class,()->service.register(" ","a@example.test","long password","long password"));
        assertThrows(IllegalArgumentException.class,()->service.register("Customer","a b@example.test","long password","long password"));
        assertThrows(IllegalArgumentException.class,()->service.register("Customer","a@example.test","long password","different"));
        assertThrows(IllegalArgumentException.class,()->service.register("Customer","a@example.test","short","short"));
    }
}
