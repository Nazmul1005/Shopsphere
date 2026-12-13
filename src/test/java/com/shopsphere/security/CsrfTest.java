package com.shopsphere.security;

import jakarta.servlet.http.HttpSession;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CsrfTest {
    private HttpSession session() {
        var values = new HashMap<String, Object>();
        return (HttpSession) Proxy.newProxyInstance(HttpSession.class.getClassLoader(), new Class<?>[]{HttpSession.class}, (proxy,method,args)-> {
            return switch(method.getName()) {
                case "getAttribute" -> values.get((String)args[0]);
                case "setAttribute" -> { values.put((String)args[0], args[1]); yield null; }
                default -> throw new UnsupportedOperationException(method.getName());
            };
        });
    }
    @Test void tokenPersistsUntilRotationAndIsBoundToOneSession() {
        var first = session(); var second = session();
        String original = Csrf.token(first);
        assertEquals(43, original.length()); assertEquals(original, Csrf.token(first));
        assertTrue(Csrf.isValid(first, original)); assertFalse(Csrf.isValid(second, original));
        String replacement = Csrf.rotate(first);
        assertNotEquals(original,replacement); assertFalse(Csrf.isValid(first,original));
        assertTrue(Csrf.isValid(first,replacement));
    }
    @Test void missingSessionMissingTokenAndIncorrectLengthAreRejected() {
        var session = session(); Csrf.token(session);
        assertFalse(Csrf.isValid(null,"x".repeat(43))); assertFalse(Csrf.isValid(session,null));
        assertFalse(Csrf.isValid(session,"")); assertFalse(Csrf.isValid(session,"x".repeat(43)));
    }
}
